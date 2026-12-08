# J2ME Chess

A lightweight Java ME chess game for classic Nokia and other MIDP 2.0 phones.

## Current build

The first playable foundation is under development. It includes:
- MIDP 2.0 / CLDC 1.1 application entry point
- Custom-rendered chessboard
- Local two-player mode on one device
- QWERTY navigation and T9 numeric controls
- Legal move filtering, check detection, castling, en passant and automatic queen promotion
- Dark and classic board palettes

## Controls

- Arrow keys or 2 / 4 / 6 / 8: move the board cursor
- Enter, fire or 5: select a piece or destination
- 0 or Back: return to the menu
- *: switch board palette
- #: switch keypad preference flag

## Build

GitHub Actions compiles the sources and runs ProGuard preverification for Java ME. The workflow publishes a JAR and JAD as downloadable build artifacts.

## Compatibility

Target platform: MIDP 2.0 / CLDC 1.1. The app is designed for QWERTY and T9 phones, but must still be tested on real devices and emulators before compatibility can be confirmed.
