# Local Wi-Fi Hotspot Multiplayer

Naija Whot Unleashed supports **2–4 players without mobile data or internet access**.

## Quick Setup
1. **Host Phone**: Open Android Settings and enable **Portable Wi-Fi Hotspot** (or connect all phones to the same Wi-Fi router).
2. **Friend Phones**: Connect to the Host's Wi-Fi Hotspot.
3. **Host**: Open **Local Multiplayer → Create Room**, choose player count (2–4), and tap **Create Room**. The Host IP address is shown on screen (commonly `192.168.43.1`).
4. **Friends**: Open **Local Multiplayer → Join Game**. Nearby rooms appear automatically via UDP broadcast discovery (`port 45456`). If a phone blocks broadcasts, type the **Host IP** manually and tap **Join Host IP**.
5. **Start**: Once players join the lobby, the Host taps **Start Match**. Optionally enable **Fill empty seats with AI** to play with fewer humans.

## Security & Reliability
- **Authoritative Host**: All moves are validated by `WhotEngine` on the Host phone.
- **Anti-Cheat Redaction**: Clients only receive their own hand cards until `ROUND_OVER`.
- **Reconnection**: Disconnected clients can reconnect using their session token.
