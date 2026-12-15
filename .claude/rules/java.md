---
paths:
  - '**/*.java'
---

# Java conventions

Tooling: Spotless formats Java (indent as in `.editorconfig`), javac runs with warnings as errors, and JUnit runs the tests; all of them run through `./gradlew check` in `npm run check:project`, and Spotless runs on staged `*.java` files. Never hand-format against the formatter.

## Javadoc on every public type and member

Editors show it on hover and use it for navigation. Write it for a reader who has never seen the code:

- First sentence: what it does, in one line. Then rules callers must know (side, thread, units, ranges, null handling).
- `@param name Description.` with no hyphen before the description. `@param <T> Description.` for type parameters.
- `@return Description.` for every non-void method; `@throws Type When it is thrown.` for every exception a caller should expect.
- `{@link Type#member}` to point at related code. A step in a documented flow links to its diagram with the string form: `@see "docs/flows/<name>.md"`.
- An `{@snippet}` or `<pre>` example when usage is not obvious from the signature.
- Units always stated: blocks, blocks per tick, ticks, seconds, Source units, degrees.

```java
/**
 * Advances the movement state by one game tick.
 *
 * <p>Pure and deterministic: the same state and input always give the same result. Runs on
 * the client for prediction and on the server for validation.
 *
 * @param state Movement state at the start of the tick.
 * @param input Player input sampled for this tick.
 * @return The movement state at the end of the tick.
 * @throws IllegalArgumentException When {@code input} holds a value outside its range.
 * @see "docs/flows/movement-tick.md"
 */
public static MovementState tick(MovementState state, MovementInput input) {
```

## Packages

Every package has a `package-info.java` with Javadoc that says what the package holds and what must not go in it (for example, "no client classes" or "no Minecraft types").

## Inline comments

One short line before a non-obvious block, saying what the next lines do or why. A reader skimming only the comments can follow the method. No comments that repeat the code. Explain every magic number by its source (`docs/PARITY.md` row) or replace it with a named constant.

## Tests

Unit tests live in each module's `src/test/java`, named `<Class>Test`, with JUnit. Game tests live with the loader module. Each test names the acceptance criterion or risk it covers in a comment (`// AC-12`, `// RISK-03`). A bug fix adds a test that fails without the fix.

## Java rules

- Records for value types, `final` fields, no mutable statics. The movement core in `common` imports no Minecraft class.
- No allocation in per tick paths (movement, HUD state); reuse objects or use primitives.
- No `System.out`; log through the loader's logger with the mod id as prefix.
- `null` only where an API forces it; mark such parameters and returns in Javadoc.
