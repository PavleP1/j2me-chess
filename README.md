# J2ME Chess

A lightweight Java ME chess game for classic Nokia phones, with the Nokia E72 as the first target.

## Implemented in the current development build

- MIDP 2.0 / CLDC 1.1 application
- Responsive board layout for landscape and portrait screens
- Vector-drawn chess pieces, legal-move dots, capture markers and move animation
- Six board themes, board flipping and move animations
- English / Serbian menu and tutorial text
- Three local player profiles with persistent per-profile statistics
- Built-in chess tutorial and move-history screen
- Configurable 5, 10 or 15 minute clock
- Optional move sound effects
- QWERTY and T9 keypad navigation
- Local two-player mode
- Five selectable AI levels (lightweight alpha-beta search)
- Undo and move hints
- Ten-minute-per-side chess clock
- Save/load using MIDP Record Management System (RMS)
- Core chess rules: legal moves, check, checkmate, stalemate, castling, en passant and queen promotion
- Optional JSR-82 Bluetooth Classic host mode and a matching Android RFCOMM companion project

## Nokia controls

- Arrow keys or 2 / 4 / 6 / 8: move cursor
- Enter, fire or 5: select a piece / destination
- 0 or Back: return to menu
- *: cycle board theme
- 7 or U: undo (undoes both turns against the computer)
- 9 or H: show a move hint
- 1 or S: save current position
- 3 or L: load saved position
- V: view move history
- #: toggle keypad preference

The main menu offers Play vs computer, Two players, Bluetooth host, Bluetooth join, Tutorial, Statistics, Settings, and Exit. For Nokia-to-Nokia play, one phone selects Bluetooth host and the other selects Bluetooth join. Settings include theme, keypad mode, AI level, language, board orientation, sound, clock duration and profile. Settings include theme, keypad mode, AI level, language, board orientation, sound, clock duration and profile.

## Bluetooth companion setup

1. Install and open the Android project in the android-companion folder with Android Studio.
2. Pair the Android phone and Nokia E72 in Android Bluetooth settings first.
3. On the Nokia, choose Bluetooth host. The Nokia waits for an incoming RFCOMM connection.
4. In the Android companion, enter the Nokia Bluetooth MAC address and tap Connect to Nokia. For Nokia-to-Nokia play, choose Bluetooth join on the second phone; it searches for the host automatically.
5. The companion uses the same RFCOMM service UUID and Java modified-UTF packet format as the MIDlet. A move packet is M|from|to|promotion, where squares are numbered a1=0 through h8=63.

The Android companion includes a playable chessboard and the same move rules as the Nokia game. In Bluetooth mode, the Nokia host plays White and Android plays Black. Both sides start from the standard position; the Android board waits for the Nokia's first move before enabling Black's turn. Bluetooth support requires JSR-82 on the Nokia; many Java ME phones do not include it. The JSR-82 API dependency in Maven is compile-time only and is not bundled into the phone JAR.

## Build

GitHub Actions compiles the MIDlet, runs ProGuard and Java ME preverification, and publishes the JAR and JAD as downloadable artifacts.

## Compatibility and testing

Target platform: MIDP 2.0 / CLDC 1.1. The current layout is designed around 320x240 landscape and 240x320 portrait screens. Emulator and real Nokia E72 testing are still required to confirm actual rendering, keypad mappings, Bluetooth support, timing and performance. AI difficulty 5 is the most CPU-intensive setting; use lower levels if the phone slows down.


### Visual presentation
The Nokia build now uses pre-rendered marble and onyx piece artwork rather than geometric placeholder shapes. The board has a beveled frame and square highlights, and moves use a longer eased travel animation with a lift and destination ripple. The sprites are kept small for older Java ME phones.
