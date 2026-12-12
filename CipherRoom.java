import java.io.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.Scanner;

// CipherRoom: Midnight at the Museum

// ---------- Interfaces ----------
interface Hintable {
    String getHint();
}

interface Scorable {
    int getScore();

    void addScore(int points);
}

// ---------- Custom exceptions ----------
class WrongAnswerException extends Exception {
    WrongAnswerException(String m) {
        super(m);
    }
}

class TimeUpException extends Exception {
    TimeUpException(String m) {
        super(m);
    }
}

class HintLimitExceededException extends Exception {
    HintLimitExceededException(String m) {
        super(m);
    }
}

// ---------- Puzzles: abstract class + inheritance ----------
abstract class Puzzle implements Serializable, Hintable {
    String question, answer, hint, story;
    int points;
    boolean solved;

    Puzzle(String q, String a, String h, int p, String s) {
        question = q;
        answer = a;
        hint = h;
        points = p;
        story = s;
    }

    abstract boolean checkAnswer(String input);   // each child decides how to check

    abstract String getType();

    public String getHint() {
        return hint;
    }
}

class RiddlePuzzle extends Puzzle {
    RiddlePuzzle(String q, String a, String h, int p, String s) {
        super(q, a, h, p, s);
    }

    boolean checkAnswer(String input) {
        return input.trim().equalsIgnoreCase(answer);
    }

    String getType() {
        return "Riddle";
    }
}

class MathPuzzle extends Puzzle {
    MathPuzzle(String q, String a, String h, int p, String s) {
        super(q, a, h, p, s);
    }

    boolean checkAnswer(String input) {
        try {
            return Integer.parseInt(input.trim()) == Integer.parseInt(answer);
        } catch (NumberFormatException e) {
            return false;   // letters instead of a number
        }
    }

    String getType() {
        return "Math";
    }
}

class CodePuzzle extends MathPuzzle {   // a code lock is also a number check
    CodePuzzle(String q, String a, String h, int p, String s) {
        super(q, a, h, p, s);
    }

    String getType() {
        return "Code Lock";
    }
}

// ---------- Room, Player, GameState ----------
class Room implements Serializable {
    String name, intro;
    ArrayList<Puzzle> puzzles = new ArrayList<>();

    Room(String name, String intro) {
        this.name = name;
        this.intro = intro;
    }
}

class Player implements Serializable, Scorable {
    static final int MAX_HINTS = 3, HINT_COST = 2;
    static int gamesPlayed = 0;

    String name;
    int score, hintsUsed;
    ArrayList<String> clues = new ArrayList<>();

    Player(String n) {
        if (n.isEmpty()) n = "Guard";
        name = n.substring(0, 1).toUpperCase() + n.substring(1);
        gamesPlayed++;
    }

    void useHint() throws HintLimitExceededException {
        useHint(HINT_COST);
    }

    void useHint(int cost) throws HintLimitExceededException {
        if (hintsUsed >= MAX_HINTS) throw new HintLimitExceededException("No hints left!");
        hintsUsed++;
        score -= cost;
    }

    public int getScore() {
        return score;
    }

    public void addScore(int p) {
        score += p;
    }
}

class GameState implements Serializable {
    Player player;
    ArrayList<Room> rooms;
    int roomIndex, secondsLeft;

    GameState(Player p, ArrayList<Room> r, int i, int s) {
        player = p;
        rooms = r;
        roomIndex = i;
        secondsLeft = s;
    }
}

// ---------- Timer: multithreading ----------
class TimerThread extends Thread {
    private volatile int secondsLeft;
    private volatile boolean running = true;

    TimerThread(int seconds) {
        secondsLeft = seconds;
        setDaemon(true);
    }

    public void run() {   // runs in the background after start()
        while (running && secondsLeft > 0) {
            try {
                Thread.sleep(1000);
                secondsLeft--;
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    int getSecondsLeft() {
        return secondsLeft;
    }

    boolean isTimeUp() {
        return secondsLeft <= 0;
    }

    void stopTimer() {
        running = false;
    }

    String time() {
        return String.format("%02d:%02d", secondsLeft / 60, secondsLeft % 60);
    }
}

// ---------- Save file: serialization ----------
class SaveFile {
    static final String FILE = "savegame.ser";

    static void save(GameState s) {
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(FILE))) {
            out.writeObject(s);
            System.out.println("Game saved!");
        } catch (IOException e) {
            System.out.println("Save failed: " + e.getMessage());
        }
    }

    static GameState load() {
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(FILE))) {
            return (GameState) in.readObject();
        } catch (Exception e) {
            return null;   // no file or unreadable file
        }
    }

    static void delete() {
        new File(FILE).delete();
    }
}

// ---------- Database: JDBC leaderboard ----------
class Database {
    static final String URL = "jdbc:mysql://localhost:3306/cipherroom_db";
    static final String USER = "root", PASS = "";

    static void saveScore(String name, int score) {
        String sql = "INSERT INTO leaderboard (player_name, score, played_at) VALUES (?, ?, NOW())";
        try (Connection con = DriverManager.getConnection(URL, USER, PASS);
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setInt(2, score);
            ps.executeUpdate();
            System.out.println("Score saved to the database.");
        } catch (SQLException e) {
            System.out.println("Database error: " + e.getMessage());
        }
    }

    static void showLeaderboard() {
        String sql = "SELECT player_name, score FROM leaderboard ORDER BY score DESC LIMIT 5";
        try (Connection con = DriverManager.getConnection(URL, USER, PASS);
             Statement st = con.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            System.out.println("\n----- TOP GUARDS -----");
            int rank = 1;
            while (rs.next()) {
                System.out.println(rank++ + ". " + rs.getString("player_name") + " - " + rs.getInt("score"));
            }
            if (rank == 1) System.out.println("No scores yet. Be the first!");
        } catch (SQLException e) {
            System.out.println("Database error: " + e.getMessage());
        }
    }
}

// ---------- The game ----------
public class CipherRoom {
    static final int TIME_LIMIT = 480;   // 8 minutes time limit

    Scanner sc = new Scanner(System.in);
    Player player;
    ArrayList<Room> rooms;
    int roomIndex;
    TimerThread timer;

    public static void main(String[] args) {
        new CipherRoom().menu();
    }

    void menu() {
        while (true) {
            System.out.println("\n=====================================");
            System.out.println("          C I P H E R R O O M        ");
            System.out.println("        Midnight at the Museum");
            System.out.println("=====================================");
            System.out.println("1. Start New Game\n2. Resume Saved Game\n3. Leaderboard\n4. Instructions\n5. Exit");
            System.out.print("> ");

            int choice;
            try {
                choice = Integer.parseInt(sc.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Enter a number from 1 to 5.");
                continue;
            }

            switch (choice) {
                case 1:
                    startNewGame();
                    break;
                case 2:
                    resumeGame();
                    break;
                case 3:
                    Database.showLeaderboard();
                    break;
                case 4:
                    System.out.println("\nSolve puzzles in 3 rooms to unlock the vault. You have 8 minutes.");
                    System.out.println("Commands: 'hint' (max 3, -2 pts), 'clues' (case notes), 'save'.");
                    break;
                case 5:
                    System.out.println("Games played: " + Player.gamesPlayed);
                    return;
                default:
                    System.out.println("Invalid choice.");
            }
        }
    }

    void startNewGame() {
        System.out.print("Enter your name, guard: ");
        player = new Player(sc.nextLine().trim());
        rooms = buildRooms();
        roomIndex = 0;
        timer = new TimerThread(TIME_LIMIT);

        say("\n12:00 AM. The Heritage Museum goes dark.");
        say("Every door slams shut, {name}. The alarm screams once, then stops.");
        say("Your radio crackles: \"Guard {name}, the Cipher Crown is in the vault.");
        say("Someone is still inside. You have 8 minutes before the cameras reset.\"");
        play();
    }

    void resumeGame() {
        GameState s = SaveFile.load();
        if (s == null) {
            System.out.println("No saved game found.");
            return;
        }
        player = s.player;
        rooms = s.rooms;
        roomIndex = s.roomIndex;
        timer = new TimerThread(s.secondsLeft);

        say("Welcome back, Guard {name}. The clock is ticking...");
        play();
    }

    // Game loop: rooms -> puzzles
    void play() {
        timer.start();
        try {
            while (roomIndex < rooms.size()) {
                Room room = rooms.get(roomIndex);
                System.out.println("\n=========== " + room.name.toUpperCase() + " ===========");
                say(room.intro);

                for (Puzzle pz : room.puzzles) {
                    if (pz.solved) continue;
                    if (!solvePuzzle(pz)) {   // false = saved and quit
                        timer.stopTimer();
                        return;
                    }
                }
                roomIndex++;
            }
            endGame(true);
        } catch (TimeUpException e) {
            endGame(false);
        }
    }

    boolean solvePuzzle(Puzzle pz) throws TimeUpException {
        System.out.println("\n[" + pz.getType() + "] (" + pz.points + " pts)\n" + pz.question);

        while (!pz.solved) {
            System.out.print("[" + timer.time() + " | Hints " + (Player.MAX_HINTS - player.hintsUsed)
                    + "] Answer / hint / clues / save: ");
            String input = sc.nextLine().trim();

            if (timer.isTimeUp()) throw new TimeUpException("The cameras have reset.");

            if (input.isEmpty()) {
                System.out.println("Please type something.");
            } else if (input.equalsIgnoreCase("hint")) {
                giveHint(pz);
            } else if (input.equalsIgnoreCase("clues")) {
                showClues();
            } else if (input.equalsIgnoreCase("save")) {
                SaveFile.save(new GameState(player, rooms, roomIndex, timer.getSecondsLeft()));
                return false;
            } else {
                try {
                    attemptPuzzle(player, pz, input);
                } catch (WrongAnswerException e) {
                    System.out.println(e.getMessage());
                }
            }
        }
        return true;
    }

    // Object as parameter
    void attemptPuzzle(Player p, Puzzle pz, String input) throws WrongAnswerException {
        if (!pz.checkAnswer(input)) throw new WrongAnswerException("Wrong answer, try again!");

        pz.solved = true;
        p.addScore(pz.points);
        p.clues.add(pz.story);   // the story line becomes a clue
        System.out.println("Correct! +" + pz.points + " points.");
        say(">> " + pz.story);
    }

    void giveHint(Puzzle pz) {
        try {
            player.useHint();
            System.out.println("HINT: " + pz.getHint() + "  (-" + Player.HINT_COST + " points)");
        } catch (HintLimitExceededException e) {
            System.out.println(e.getMessage());
        }
    }

    void showClues() {
        System.out.println("\n--- CASE NOTES ---");
        if (player.clues.isEmpty()) System.out.println("Nothing yet.");
        for (int i = 0; i < player.clues.size(); i++) {
            say((i + 1) + ". " + player.clues.get(i));
        }
    }

    void say(String text) {
        System.out.println(text.replace("{name}", player.name));
    }

    void endGame(boolean won) {
        timer.stopTimer();

        if (won) {
            player.addScore(timer.getSecondsLeft() / 10);   // time bonus
            int s = player.getScore();

            String rank;
            if (s >= 165) rank = "Chief Inspector";
            else if (s >= 155) rank = "Detective";
            else if (s >= 145) rank = "Rookie Guard";
            else rank = "Trainee";

            say("\nThe vault swings open just as Dr. Rao reaches for the Crown!");
            say("Police rush in. \"Good work, Guard {name}. The museum is safe.\"");
            System.out.println("\nFinal score: " + s + "  |  Rank: " + rank);
        } else {
            System.out.println("\nTIME'S UP! The cameras have reset.");
            say("Dr. Rao slips out through the skylight. The Crown is gone, Guard {name}.");
            System.out.println("Final score: " + player.getScore());
        }

        Database.saveScore(player.name, player.getScore());   // JDBC insert
        SaveFile.delete();
    }

    // ---------- Story content ----------
    ArrayList<Room> buildRooms() {
        ArrayList<Room> list = new ArrayList<>();

        Room gallery = new Room("The Gallery",
                "Moonlight falls across the paintings. One display case is already empty.");
        gallery.puzzles.add(new RiddlePuzzle(
                "I follow you in sunlight and vanish in darkness. What am I?",
                "shadow", "Look at the ground.", 10,
                "The statue's shadow points to a hidden panel."));
        gallery.puzzles.add(new MathPuzzle(
                "The wall has 4 rows of 6 paintings. 5 are missing. How many remain?",
                "19", "4 x 6, then subtract 5.", 10,
                "Five paintings were taken. This was planned."));
        gallery.puzzles.add(new CodePuzzle(
                "Lock code = days in a week x 100 + months in a year.",
                "712", "7 x 100 = 700, plus 12.", 15,
                "The door unlocks. On the floor: a torn keycard marked 'A.R.'"));

        Room archive = new Room("The Archive",
                "Dusty shelves, old ledgers and a flickering lamp.");
        archive.puzzles.add(new RiddlePuzzle(
                "The more of me there is, the less you see. What am I?",
                "darkness", "Turn off the lights.", 10,
                "The emergency lights flicker on."));
        archive.puzzles.add(new MathPuzzle(
                "The log shows 12 morning, 18 afternoon and 7 evening visitors. 5 left early. How many stayed?",
                "32", "Add all three, then subtract 5.", 15,
                "One signature appears AFTER closing time."));
        archive.puzzles.add(new CodePuzzle(
                "Cabinet code = hours in a day x 5 + 11.",
                "131", "24 x 5 = 120.", 15,
                "Inside is a notebook in the same handwriting as that signature."));

        Room vault = new Room("The Vault",
                "A thick steel door, a glowing keypad, and the Crown behind glass.");
        vault.puzzles.add(new RiddlePuzzle(
                "What can you break without ever touching it?",
                "promise", "Think of something you give.", 15,
                "A recorded voice: 'I promised to protect this place...' It is the curator, Dr. Rao!"));
        vault.puzzles.add(new MathPuzzle(
                "The Crown has 5 bands of 8 gems. 6 gems are fake. How many are real?",
                "34", "5 x 8 = 40.", 20,
                "The real gems are still here. The thief wanted something else."));
        vault.puzzles.add(new CodePuzzle(
                "FINAL LOCK: the thief's initials are A.R. Write their alphabet positions together.",
                "118", "A is 1st. R is 18th.", 25,
                "The vault opens."));

        list.add(gallery);
        list.add(archive);
        list.add(vault);
        return list;
    }
}