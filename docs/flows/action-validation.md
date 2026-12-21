# Action validation

How the server accepts or refuses an action the client predicted, in lockstep with the client's ticks. Entry point: the `minelock:m` action payload, dispatched by H-19 in `ServerGamePacketListenerImpl.handleCustomPayload`.

```mermaid
sequenceDiagram
  participant controller as ClientMovementController
  participant listener as ServerGamePacketListenerImpl
  participant validator as ActionValidator
  participant envelope as SpeedEnvelope
  controller->>controller: predict action at client tick n
  controller->>listener: action payload (tick n)
  controller->>listener: move packet
  controller->>listener: tick end packet
  listener->>validator: check action at tick n
  alt accepted
    validator->>listener: spend stamina, fall reset, sounds for others
  else refused
    validator->>controller: correction payload (state at tick n)
    listener->>controller: teleport to last accepted position
    controller->>controller: replay stored inputs from tick n
  end
  listener->>envelope: displacement of the move
  envelope-->>controller: correction and teleport when over the ceiling
  listener->>validator: advance one client tick
```

| Node       | Code                                                                                                           |
| ---------- | -------------------------------------------------------------------------------------------------------------- |
| controller | `fabric` client `movement` `ClientMovementController`; corrections arrive through H-20                         |
| listener   | `ServerGamePacketListenerImpl`: H-19 payloads, H-22 `handleMovePlayer`, H-21 `handleClientTickEnd`, `teleport` |
| validator  | `common` `core.validate` `ActionValidator`, with `MovementCore` and `WorldProbe`                               |
| envelope   | `common` `core.validate` `SpeedEnvelope`                                                                       |
