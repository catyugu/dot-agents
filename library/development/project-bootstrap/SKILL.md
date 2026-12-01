---
name: project-bootstrap
description: Bootstrap project from a just-runnable program to a project with sound foundations. Use this skill when you are starting any project, or turning a prototype into a real maintainable project.
version: "1.0.0"
author: "catyugu"
license: "MIT"
---

# Project Bootstrap

Start from a working prototype, establish the essential foundations, and make the project consistent, maintainable, and reproducible.

## Principles

- Keep the project as simple as its current requirements allow. Establish foundations early without implementing speculative features or infrastructure.
- Prefer native language and ecosystem mechanisms. Introduce custom infrastructure only when existing mechanisms are insufficient.
- ASK USER IF YOU'RE HESITATING. Don't make major decisions by yourself.

## 1. Get Something Running

- Start with a small runnable program: one or a few files, a representative input, and observable or verifiable output.
- If nothing runs yet, implement the smallest meaningful operation or workflow first.
- Use the working prototype to understand actual requirements before committing to a directory structure, abstraction, or architectural design.
- Experiment when necessary, but remove discarded implementations and temporary infrastructure once their purpose has been served.

## 2. Establish the Environment and Toolchain

- Choose one authoritative toolchain and dependency-management approach per language or ecosystem.
- Distinguish system prerequisites from project dependencies. Do not rely on undeclared global packages or machine-specific environment modifications.
- Keep generated files, downloaded dependencies, build artifacts, credentials, and machine-local state out of version control unless explicitly required.

Common examples:

| Language | Toolchain or manager | Project declarations                              |
| -------- | -------------------- | ------------------------------------------------- |
| Python   | uv                   | `pyproject.toml`, `.python-version`, `uv.lock`    |
| Node.js  | pnpm                 | `package.json`, `pnpm-lock.yaml`                  |
| Rust     | Cargo                | `Cargo.toml`, `Cargo.lock`, `rust-toolchain.toml` |
| C, C++   | CMake                | `CMakeLists.txt`, dependency version declarations |
| .NET     | .NET SDK             | Project files, `global.json`                      |
| Go       | Go toolchain         | `go.mod`, `go.sum`                                |
| JVM      | Gradle               | Build files, Gradle wrapper                       |

## 3. Establish the Working Loop

Define the applicable development stages:

| Stage               | Purpose                                         |
| ------------------- | ----------------------------------------------- |
| Setup               | Prepare the environment and dependencies.       |
| Build               | Produce the project artifacts.                  |
| Test                | Execute correctness and regression checks.      |
| Benchmark(optional) | Measure or compare performance if this counts.  |
| Run                 | Execute the program, example, or consumer.      |
| Check               | Check formatting and static correctness.        |
| Package(optional)   | Prepare distributable artifacts, if applicable. |

- Prefer native commands. Add scripts or wrappers only when they meaningfully simplify repeated work.
- Add benchmark only when it is actually needed.
- Document the commands once and make them discoverable from `README.md` and `AGENTS.md`.
- Use the same underlying commands for local development and automated verification.
- Verify that the documented working loop actually works.

## 4. Establish the Foundations

Decide the following as applicable to the project. Record consequential decisions and project-wide conventions in a concise, durable location, such as `AGENTS.md` or `docs/design.md`.

### Types and Data Structures

- Determine the fundamental types and data structures according to actual domain semantics and operations.
- Establish consistent conventions for numerical types, identifiers, indices, units, and representations where relevant.
- Define the invariants, valid states, identity, ownership, mutation, and lifetime of important data structures.
- Prefer direct representations with strong contracts. Avoid unnecessary nullability, flags, variants, conversions, and duplicated information.
- Introduce dedicated types, aliases, and generic parameters only when they provide meaningful semantics or consistency.

### Project Structure

- Organize code according to actual responsibilities and dependencies. Keep the initial structure small.
- Establish clear ownership and boundaries for components that have distinct responsibilities.
- Keep public contracts explicit and private implementation details private.
- Decide import conventions and dependency directions where module boundaries exist.
- Establish useful boundaries early, but do not introduce abstraction layers or extension mechanisms without actual requirements.

### Assertions

- Separate programming errors from invalid external input.
- Use assertions to express internal invariants, not to validate ordinary user input.
- Validate data at the appropriate boundary and rely on established invariants internally.
- Distinguish debug-only assertions from checks that must remain active in production.

### Error Handling

- Establish a consistent error-handling model appropriate to the language and project.
- Define how expected failures are reported and where unexpected failures propagate.
- Catch errors only where meaningful handling, recovery, or translation occurs.
- Do not silently swallow errors or introduce unjustified fallback behavior. Define defaults in one authoritative place.
- For executable programs, establish meaningful exit status and diagnostic conventions.

### Logging

- Determine whether the project actually requires logging.
- When logging is needed, configure it at the application boundary and establish consistent levels, formats, and output destinations.
- Keep diagnostics separate from machine-readable results.
- Log meaningful events and failure context. Avoid routine internal logging and unnecessary logging infrastructure.
- Library code should not impose logging configuration on its consumers.

### Public Surface

- Say explicitly what is public: `__all__`, `pub` versus private modules, a header listing exported names, `pub(crate)` where it applies.
- For C/C++: consider using some conventional macros to export things so that it can be built on different platforms and toolchains.
- Everything else is private by default. Every exported name is a promise that owes a docstring and a test.
- No compat aliases or re-export shims. Rename outright and fix the callers.
- Scattered exports are not an API. One entry module that re-exports the intended surface, or none.

### Testing

- Choose appropriate testing tools and establish the organization and granularity of tests.
- Test meaningful behavior, invariants, public contracts, and representative integration workflows. Never test behaviors that have been guaranteed by the source code or the type constraints literally.
- Prefer a small, coherent test suite over fragmented tests of individual functions and implementation details.
- Do not introduce coverage targets without a concrete verification requirement.
- Keep benchmarks and exploratory experiments separate from routine regression tests.

## 5. Integration and Distribution

Introduce integration and distribution infrastructure according to actual project requirements.

- For projects intended for ongoing collaboration, establish a minimal CI workflow.
- Determine the supported platforms, toolchains, and relevant feature combinations. Keep the verification matrix proportional to these commitments.
- Use native installation, packaging, and distribution mechanisms wherever possible.
- Maintain one authoritative source of version information and dependency declarations.
- For distributed libraries, verify that an independent consumer can install, build against, and execute the installed artifact.
- Introduce automated deployment and release workflows only when there is an actual delivery requirement.

## 6. Record Project Conventions

- Keep `README.md` focused on the project's purpose, prerequisites, installation, and usage.
- Use `AGENTS.md` to establish actionable project-specific development and engineering conventions.
- Document important design decisions and contracts where they cannot be adequately expressed by the implementation itself.
- Enforce important conventions through types, visibility, build configuration, dependency declarations, formatters, and existing analysis tools wherever practical.
- Keep documentation and enforcement mechanisms proportional to the project. Avoid duplicate information, elaborate document hierarchies, and unnecessary custom checks.

## Done Looks Like

- A meaningful program or workflow runs successfully.
- The environment and development workflow are reproducible.
- Fundamental types, data contracts, responsibilities, and ownership are clear.
- Project-wide conventions are established and consistently applied.
- Meaningful tests protect the important behavior.
- Installation and distribution work where applicable.
- No unnecessary prototype code, dependencies, abstractions, or infrastructure remain.
