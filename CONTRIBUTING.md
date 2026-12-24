# Contributing

Thanks for your interest in contributing to **Art in Frame**!

## Commit convention

This repository follows [Conventional Commits](https://www.conventionalcommits.org).
Each commit message is structured as:

```
type(scope)?: description

[optional body]

[optional footer(s)]
```

### Types

| Type       | Use                                            |
|------------|------------------------------------------------|
| `feat`     | a new feature                                  |
| `fix`      | a bug fix                                       |
| `docs`     | documentation only                             |
| `style`    | formatting / no logic change                   |
| `refactor` | code change that neither fixes nor adds a feature |
| `test`     | adding or correcting tests                     |
| `chore`    | tooling, build, repo hygiene                   |
| `build`    | build system or dependencies                   |
| `ci`       | CI/CD configuration and scripts                |
| `perf`     | a performance improvement                      |

### Scope (optional)

Use a short scope to point at the area, e.g. `feat(ui):`, `fix(dream):`, `docs(api):`.

### Examples

```
feat(ui): add baroque gold frame thumbnail
fix(dream): prevent white flash during crossfade
docs: update architecture matrix
chore: bump compose to 1.13.1
```

### Breaking changes

Mark a breaking change with `!` after the type/scope and a `BREAKING CHANGE:` footer:

```
feat(api)!: change catalog schema v1 -> v2

BREAKING CHANGE: catalog.json now requires schemaVersion >= 2
```

## Before opening a PR

- Keep the tool matrix green: `./gradlew testDebugUnitTest jacocoTestReport lint`.
- Component tests run on a TV emulator: `./gradlew connectedDebugAndroidTest`.
- Never commit secrets, keystores or `local.properties` (see `.gitignore`).