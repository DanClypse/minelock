# Session handshake

How a client and a server agree that both run MineLock and on which settings, at login. Mechanics stay off until the settings arrive. Entry point: H-23 at the end of `ClientPacketListener.handleLogin`.

```mermaid
sequenceDiagram
  participant client as ClientMovementController
  participant server as MineLockServerSession
  client->>server: hello (protocol)
  alt server runs MineLock with the same protocol
    server->>server: mark the connection as MineLock
    server->>client: settings (server keys, locked client keys)
    client->>client: mechanics on, locked options shown as locked
  else vanilla server
    server->>server: drops the hello as a DiscardedPayload
    client->>client: mechanics stay off, dash key sprints
  else protocol mismatch
    server->>server: log one line, treat as vanilla
    client->>client: mechanics stay off, log one line
  end
```

| Node   | Code                                                                                                  |
| ------ | ----------------------------------------------------------------------------------------------------- |
| client | `fabric` client `movement` `ClientMovementController`; hello from H-23, settings through H-20         |
| server | `fabric` main `server` `MineLockServerSession` on the connection; hello through H-19; codec from H-18 |
