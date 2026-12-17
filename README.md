# SNAKE & TRAP

**SNAKE & TRAP** is a Fantasy Multiplayer Board Game written 100% in **Java 21 LTS** with **JavaFX**, **Java TCP Sockets**, **Maven**, and **JUnit 5**.  
Race across a dynamic 10×10 Snake & Ladder board while drafting from **25 strategy cards**, placing **secret hidden traps**, collecting **gold coins**, trading in a **rotating Card Shop**, and surviving **Random Events** with 2–4 players over LAN / Wi-Fi.

---

## Features

- **100% Pure Java 21 + JavaFX** (no Python, JavaScript, HTML, Node.js, or external database)
- **Authoritative Client-Server TCP Multiplayer**:
  - Embedded Host Server (1-click host inside `CREATE ROOM`) or standalone Dedicated Server (`ServerMain`)
  - Create Room (Public / Private, 2–4 players, auto 6-char Room ID) & Join Room (by Room ID or live Public Room Browser)
  - Lobby with unique player token colors (**Red**, **Blue**, **Green**, **Yellow**), Ready system, Host controls, and optional AI Bots
  - Heartbeat (`PING`/`PONG`), timeout & disconnect detection, and session Reconnect handling
  - Secure length-prefixed JSON framing (256 KB max frame cap, strict command validation, zero unsafe `ObjectInputStream` deserialization)
- **25 Playable Cards** (`CardManager` + decoupled `CardEffect` engine):
  - **10 Trap Cards (3 Coins)**: Pitfall, Bomb, Sticky Trap, Ice Trap, Storm, Swap Position, Coin Theft, Giant Snake, Slippery Ground, Curse
  - **10 Luck Cards (4 Coins)**: Lucky Coin, Golden Bonus, Jump Forward, Protection, Golden Shield, Dice Reroll, Teleport, Recovery, Lucky Dice, Curse Removal
  - **5 Special Cards (5 Coins)**: Double Trap, Steal Luck, Time Rewind, Golden Ladder, Snake Call
  - Pre-match 5-of-25 unique deck draft before gameplay starts
- **10×10 Boustrophedon Board & Dynamic Snakes/Ladders**:
  - 100 numbered tiles (`Start`, `Finish`, `Coin`, `Bonus`, `Trap`, `Snake`, `Ladder`, `Special`, `Normal`)
  - 5 random non-overlapping Snakes and 5 Ladders with zero-loop integrity validation
  - Smooth animated player tokens with automatic non-overlapping offsets when sharing a tile
- **Secret Trap System (`TrapManager`)**:
  - Up to 3 active traps per player (+1 with *Double Trap*), strictly hidden from opponents via server-side per-recipient state filtering
- **Economy & Rotating Card Shop**:
  - Every player starts with 5 coins (balance never negative); shop refreshes stock every 3 rounds
- **8 Random Events (Every 3 Rounds)**:
  - Snake Migration, Ladder Shift, Coin Rain, Treasure Hunt, Trap Storm, Lucky Day, Bad Luck, Double Reward
- **Settings & Procedural Sound Synthesizer**:
  - Pure Java audio effects (Dice, Coins, Ladder, Snake, Card, Trap, Victory), Volume slider, Animations toggle & speed, and Resolution selector (`1366×768`, `1600×900`, `1920×1080`)

---

## Project Structure

```text
src/
├── main/
│   ├── java/com/snakeandtrap/
│   │   ├── Main.java               # JavaFX Application entrypoint
│   │   ├── Launcher.java           # Fat-JAR launcher entrypoint
│   │   ├── ServerMain.java         # Standalone Dedicated LAN Server CLI
│   │   ├── game/                   # GameManager, GameBoard, Dice, TurnManager, CardManager,
│   │   │                           # CardEffect, CardShop, TrapManager, RandomEventManager, VictoryManager
│   │   ├── model/                  # Player, Card, CardType, Trap, Snake, Ladder, Tile, TileType, GameState
│   │   ├── network/                # GameServer, GameClient, ClientHandler, NetworkMessage, ConnectionManager
│   │   ├── room/                   # Room, RoomManager, RoomPlayer
│   │   ├── ui/                     # MainMenu, MultiplayerMenu, CreateRoomScreen, JoinRoomScreen,
│   │   │                           # LobbyScreen, CardSelectionScreen, GameScreen, CardShopScreen,
│   │   │                           # VictoryScreen, SettingsScreen, HowToPlayScreen, BoardCanvas,
│   │   │                           # SceneManager, SoundManager
│   │   └── util/                   # Constants, GameLogger, NetworkConfig, GameSettings
│   └── resources/styles/
│       └── fantasy-theme.css       # Fantasy Board Game JavaFX CSS theme
└── test/
    └── java/com/snakeandtrap/
        ├── GameCoreTest.java
        ├── CardAndTrapTest.java
        └── MultiplayerNetworkTest.java
```

---

## Prerequisites

- **Windows 10 / Windows 11** (64-bit)
- **Java 21 LTS (JDK 21)**
- **Apache Maven 3.9+**

---

## Build, Test & Run

### 1. Build & Run All Unit + TCP Multiplayer Tests
```powershell
mvn clean test
```

### 2. Package Executable Shaded JAR
```powershell
mvn clean package
```
This creates `target/snake-and-trap-1.0.0.jar`.

### 3. Run the Game Client (GUI)
Double-click `run-game.bat`, or run:
```powershell
mvn javafx:run
```
or with the packaged JAR:
```powershell
java -jar target\snake-and-trap-1.0.0.jar
```

### 4. Run Standalone Dedicated Server (Optional)
Double-click `run-server.bat`, or run:
```powershell
java -cp target\snake-and-trap-1.0.0.jar com.snakeandtrap.ServerMain 55555
```

---

## How to Play Over LAN / Wi-Fi

1. **Host (Player 1)**:
   - Launch **SNAKE & TRAP** → click **PLAY WITH FRIENDS** → **CREATE ROOM**.
   - Keep **"Host TCP Server on this PC"** checked, choose Room Name, Max Players (2–4), Public/Private, and click **CREATE ROOM & OPEN LOBBY**.
   - Share your **Host LAN IP** (shown in the Lobby header) and **6-character Room ID** with friends.
   - *(Tip: Allow Java through Windows Defender Firewall when prompted on port `55555`.)*
2. **Friends (Players 2–4)**:
   - Launch **SNAKE & TRAP** on any PC on the same Wi-Fi/LAN → click **JOIN ROOM**.
   - Enter the Host's **Server IP**, Port (`55555`), your name, and either type the **Room ID** or click **BROWSE PUBLIC ROOMS**.
3. **Lobby & Draft**:
   - Pick unique token colors (`RED`, `BLUE`, `GREEN`, `YELLOW`) and click **READY**.
   - Host clicks **START GAME** → everyone drafts **5 unique cards** from 25 → **CONFIRM DECK** → Battle to Tile 100!
4. **Solo / Quick Test**:
   - Click **PLAY (QUICK MATCH)** on the Main Menu to start a local TCP server with an AI Bot immediately, or use **+ ADD BOT** inside any Lobby.
