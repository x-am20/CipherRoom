# CipherRoom: Midnight at the Museum

A text-based escape-room mystery game written in Java. It is midnight at the Heritage Museum, every door has locked, and the Cipher Crown is in the vault. Someone is still inside. You are the guard, and you have **8 minutes** to solve puzzles in three rooms and unlock the vault before the cameras reset.

## Features

- **3 rooms, 9 puzzles:** The Gallery, The Archive and The Vault, each with a riddle, a math puzzle and a code lock.
- **Live countdown timer:** runs in a background thread while you play.
- **Hint system:** up to 3 hints per game, each costing 2 points.
- **Case notes:** every solved puzzle adds a story clue you can review with `clues`.
- **Save and resume:** save your progress mid-game and continue later.
- **Leaderboard:** scores are stored in a MySQL database and the top 5 are shown from the menu.
- **Ranks:** your final score earns you a rank when you win.

## Concepts Used

| Concept | Where it is used |
|---|---|
| Abstraction and inheritance | `Puzzle` (abstract) with `RiddlePuzzle`, `MathPuzzle` and `CodePuzzle` |
| Interfaces | `Hintable`, `Scorable` |
| Method overloading | `Player.useHint()` and `Player.useHint(int cost)` |
| Custom exceptions | `WrongAnswerException`, `TimeUpException`, `HintLimitExceededException` |
| Multithreading | `TimerThread` counts down in the background |
| File I/O and serialization | `SaveFile` saves and loads `GameState` to `savegame.ser` |
| JDBC | `Database` saves and reads leaderboard scores from MySQL |
| Collections | `ArrayList` for rooms, puzzles and clues |

## Requirements

- Java JDK 8 or higher
- MySQL server (only needed for the leaderboard)
- [MySQL Connector/J](https://dev.mysql.com/downloads/connector/j/) (this project was built with `mysql-connector-j-8.0.32.jar`)

## Database Setup

Create the database and table before running the game:

```sql
CREATE DATABASE cipherroom_db;
USE cipherroom_db;

CREATE TABLE leaderboard (
    id INT AUTO_INCREMENT PRIMARY KEY,
    player_name VARCHAR(50) NOT NULL,
    score INT NOT NULL,
    played_at DATETIME NOT NULL
);
```

The connection settings are at the top of the `Database` class in `CipherRoom.java`:

```java
static final String URL = "jdbc:mysql://localhost:3306/cipherroom_db";
static final String USER = "root", PASS = "";
```

Change the user and password to match your MySQL setup. If the database isn't available, the game still runs but shows a "Database error" message when saving or viewing scores.

## How to Run

Compile (adjust the jar path to where yours is saved):

```bash
javac -cp ".;path/to/mysql-connector-j-8.0.32.jar" CipherRoom.java
```

Run:

```bash
java -cp ".;path/to/mysql-connector-j-8.0.32.jar" CipherRoom
```

> On Linux and macOS, use `:` instead of `;` in the classpath.

## How to Play

1. Choose **Start New Game** and enter your name.
2. Solve the puzzles in each room by typing your answer.
3. Use these commands at any prompt:

| Command | What it does |
|---|---|
| `hint` | Shows a hint (max 3 per game, costs 2 points each) |
| `clues` | Shows the case notes collected so far |
| `save` | Saves your progress and returns to the menu |

4. Solve all 9 puzzles before the timer hits `00:00` to open the vault.

## Scoring

- Each puzzle is worth 10 to 25 points. Solving all 9 gives **135 points**.
- Each hint costs **2 points**.
- Winning adds a **time bonus** of the seconds left divided by 10.
- Your final score decides your rank, from Trainee up to Chief Inspector.

## Project Structure

```
CipherRoom/
├── CipherRoom.java    # All game classes and the main method
├── savegame.ser       # Created when you save a game (not tracked)
└── README.md
```

## Author

Made by **Aashi** as an MCA Java project.
