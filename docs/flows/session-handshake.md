# Session handshake

How a client and a server agree that both run MineLock and on which settings, at login. Mechanics stay off until the settings arrive. Entry point: H-23 at the end of `ClientPacketListener.handleLogin`.

```mermaid
sequenceDiagram
  participant client as MineLockClientSession
  participant server as MineLockServerSession
  client->>server: hello (protocol)
  alt server runs MineLock with the same protocol
    server->>server: mark the connection as MineLock
    server->>client: settings (server keys, locked client keys)
    client->>client: server config in use, locks applied, mechanics on if enabled
  else vanilla server
    server->>server: drops the hello as a DiscardedPayload
    client->>client: mechanics stay off, dash key sprints
  else protocol mismatch
    server->>server: log one line, treat as vanilla
    server->>client: hello (the server's protocol)
    client->>client: mechanics stay off, log one line
  end
```

Hello is the one payload whose layout never changes between protocols, so each side can read the other's. A server answers one hello per connection; a client that never says hello is never marked and is sent nothing (AC-109).

| Node   | Code                                                                                                                                    |
| ------ | --------------------------------------------------------------------------------------------------------------------------------------- |
| client | `fabric` client `movement` `MineLockClientSession` on `ClientPacketListener`; hello from H-23, settings and hello through H-20          |
| server | `fabric` main `server` `MineLockServerSession` on the connection; hello through H-19, settings from `MineLockPayload.Settings.of`; H-18 |
