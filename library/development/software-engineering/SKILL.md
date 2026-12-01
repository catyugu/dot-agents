---
name: software-engineering
description: Software engineering habits that decide whether a change holds up — system-level thinking, naming and code style, module boundaries, data-oriented design, logging and error handling, comments and docs, tests, refactoring, and build/dependency/distribution discipline. Load it when writing or reviewing code in any language, planning or carrying out a refactor, deciding whether to add an abstraction or a dependency, setting logging and error-handling policy, or shaping build, CI and packaging for a project.
version: "2.0.0"
author: "catyugu"
license: "MIT"
---

# Software Engineering

## 1. Basic Principles

- Software engineering is systems engineering; code is only one part of it.
- Aim for simple, clear, efficient, and reliable systems. Once functionality and correctness requirements are met, reduce the amount of code, documentation, build, integration, and distribution system as much as possible, along with abstraction levels, runtime overhead, and maintenance burden.
- Design only for confirmed requirements. Do not build mechanisms in advance for imagined use cases, possible future features, or boundary cases that do not yet exist.
- Avoid meaningless abstraction. Abstraction usually means coupling. Introduce an abstraction only when it genuinely expresses clear semantics or significantly reduces complexity.
- Every new abstraction, dependency, configuration option, and mechanism should have a concrete purpose.

## 2. Modules and Data Design

### Modules and Overall Design

- Each module should have a clear, stable responsibility; avoid several modules overlapping on the same work.
- Module dependencies should be as unidirectional, clear, and traceable as possible; avoid circular dependencies. A reasonable amount of code duplication is acceptable when it avoids unnecessary cross-module coupling and indirection.
- A module should have a clear, distinct function; avoid intermediate modules that only forward or aggregate.
- Modules should depend on each other's declared contracts, never on each other's private implementation. Keep public interfaces explicit and small, and do not bypass module boundaries.
- Inside a module, trust the input data (usually only the necessary assertions at the start of a function; avoid check branches). At interfaces and on the user side, stay wary of input data.

### Data and Operations

- Think in terms of data-oriented programming: pure data containers generally should not provide any member functions; only containers that need specific semantics (sparse matrices, quaternions, and the like) should provide limited, essential member functions.
- Define the semantics, invariants, valid states, identity, ownership, and lifetime of important data structures. Establish these contracts as early as possible and preserve them throughout the system.
- Make invalid states unrepresentable where practical. Use nullable types, Boolean flags, and variants only when they express actual domain semantics, not to compensate for incomplete contracts or represent redundant information.
- Each mutable state should have exactly one authoritative owner. Avoid independently maintained copies of the same state. Derived state and caches should have clear reconstruction and invalidation rules.
- Make resource ownership, mutation, and lifetime explicit. Avoid hidden mutable state and implicit dependencies on invocation order.
- Always avoid multiple inheritance; what multiple inheritance can accomplish can usually be accomplished with composition.
- A function should avoid too many parameters. With more than four parameters, check whether it has too many responsibilities. Do not treat parameter count as a hard limit, though. Several independent, clearly meaningful parameters are usually better than a configuration object that lacks real semantics.

## 3. Writing Code

### Style and Naming

- Keep naming style consistent and follow the conventions of the language and its ecosystem used by the project.
- Names, interfaces, and control flow should be as self-explanatory as possible rather than relying on comments and documentation.
- Use consistent terminology for the same concept throughout the project. Do not use the same terminology for concepts with different semantics.
- Avoid anything that seriously harms readability, such as overly compressed expressions, complex nested conditions, and multi-level nested function calls.
- Prefer verbose but easy to understand and test code over clever, terse, hard-to-read code.

### Assertions and Validation

- Validate and normalize external data at the appropriate boundary. Establish internal data contracts before passing data to downstream operations.
- Inside a trusted module, trust the established data contracts (usually only the necessary assertions at the start of a function; avoid redundant check branches).
- Use assertions for internal invariant violations, not ordinary invalid external input. Distinguish debug-only assertions from checks that must remain active in production.
- Do not introduce defensive checks, nullable types, or fallback branches for states that the established contracts exclude.

### Logging, Exceptions, and Unexpected Behavior

- Always manage default and fallback values in one place; never scatter them. Do not fall back without a clear reason or business requirement; invalid data should follow the established error path.
- Introduce logging according to actual project requirements. Logs should always be consistent and leveled; the default level is usually INFO, and DEBUG-level logs are usually only needed while debugging. Avoid overusing logs: apart from DEBUG-level entries, no log should be emitted inside a hot loop.
- Establish one error-handling style inside the program. Catch exceptions only where meaningful handling, recovery, or translation occurs. A try-catch deep in the system can hide real errors and lead to performance fluctuations and testing difficulties.
- Do not silently swallow errors, fabricate successful results, or use retries and timeouts to conceal unresolved problems.

### Comments and Documentation

- Do not overuse comments. Naming, interface design, and code style should be as self-explanatory as possible without them. Always, and only, comment where it is necessary:
  - There are implicit data contracts, preconditions, or side effects.
  - The function and parameter names do not convey the meaning on their own. (For example, which unit do quantities carry?)
  - The data layout has a specific contract. (For example, what each dimension of a multidimensional array means, what each offset level of a flattened one-dimensional array means, or what each bit in a network or hardware control protocol means.)
  - The business logic is not obvious from the code itself (for example, an uncommon formula or a bit-twiddling trick is used).
- Avoid long comments that explain implementation details. Such comments go stale as soon as the implementation changes.
- A README should help users understand the project quickly, install it, and get started; it should not become a collection of every internal detail.
- Separate user-facing usage instructions from maintainer-facing design notes.
- Where possible, generate detailed documentation from code and comments with automated tools instead of maintaining large amounts of interface documentation by hand.
- Keep information in one authoritative location. Avoid maintaining the same contract or convention independently in several documents.
- Keep documentation concise, accurate, and up to date. Stale content can be deleted outright; no historical migration record is needed for every internal refactor. Avoid maintaining process documents, checklists, and auxiliary tools that serve no real purpose.

## 4. How to Refactor

### Refactoring Principles

- Refactoring should have a clear goal, such as reducing complexity, eliminating duplication, clarifying responsibilities, improving interfaces, improving performance, or fixing a real defect.
- Before changing anything, understand the existing code's call relationships, data contracts, and actual uses, so that a local change does not create duplicated logic or confused responsibilities in other modules.
- Prefer subtraction. Before introducing a new abstraction, check whether deleting, merging, inlining, moving, or unifying existing implementations solves the problem.
- Refactoring should not expand the public interface, dependency scope, or user-visible configuration surface without reason.
- While preserving the required functionality and behavior, change the internal structure boldly; do not patch locally and leave an unreasonable design in place.
- Fix defects at the layer responsible for them. Do not compensate for defective contracts or architecture with additional branches, wrappers, checks, or state elsewhere.
- For refactoring intended to reduce complexity, aim for maximum deletion and minimum necessary addition. Moving code between modules or layers does not itself constitute simplification.
- Do not sacrifice performance, readability, or testability to shorten the code.
- A refactor may rewrite or delete tests that depend on the old internal structure in the same change; do not keep an unreasonable production interface just so old tests keep passing.

### Removing Redundancy

- Remove duplicate checks for boundary cases that do not exist.
- Remove extension points, configuration parameters, and generalization mechanisms built for requirements that do not yet exist.
- Remove functions, classes, modules, caches, and helper scripts that have no actual consumers or have lost their purpose.
- Remove old implementations that a new implementation replaced.
- Eliminate duplicate data structures, type conversions, wrapper functions, and multiple implementations of the same logic.
- Delete intermediate layers, aggregation layers, and pure forwarding interfaces with no clear purpose.
- Clean up special branches, duplicated defaults, and scattered compatibility logic left behind by historical evolution.
- Do not retain compatibility aliases, shims, or parallel implementations solely for internal callers. Update the callers directly. Preserve compatibility where the project has actual commitments to external consumers.
- Remove dead comments, outdated documentation, old implementations, and their now-invalid tests.
- Remove obsolete dependencies, build options, scripts, and automation together with the functionality they supported.

## 5. Testing and Verification

- Tests should verify actual behavior, invariants, interface contracts, and critical boundary and error paths.
- Prefer tests that cover real usage over large numbers of low-value boilerplate tests written for coverage.
- Do not test trivial forwarding, source code structure, the configured behavior of mocks, or properties already guaranteed by the language or type system. Use independent expected results or invariants rather than duplicating the implementation under test.
- When fixing a defect, add a regression test that reliably reproduces the problem wherever possible. Extend an existing test when it already covers the relevant contract or workflow.
- Keep tests at the appropriate layer and respect module boundaries. Do not expose private implementations or introduce production abstractions solely for testing convenience.
- Test code should follow the same principles of simplicity and maintainability. Avoid building test frameworks whose complexity exceeds that of the application or library itself.
- Keep benchmarks and exploratory experiments separate from routine regression tests.
- Do not weaken contracts, assertions, or tests merely to obtain a passing result. Report actual verification results and known limitations accurately.

## 6. Engineering and Distribution

### Build and Dependencies

- Prefer the mature, standard build and dependency management mechanisms of the language ecosystem; do not maintain by hand what a mature tool already does.
- Dependencies should stay explicit, traceable, and version (range) determined. When introducing a dependency, weigh its build cost, transitive dependencies, and distribution cost.
- Public interfaces should expose as little third-party implementation detail as possible, so an internal dependency does not accidentally become one users must carry.

### Cross-Platform Applications

- Unify build logic across platforms as far as possible. Introduce platform-specific handling only where real platform differences exist, and localize it.
- Do not require users to install a pile of tools or libraries before they can build the project.
- Do not significantly increase the build and installation burden on downstream users for the convenience of internal development.

### Automated Integration and Deployment

- Clearly separate the responsibilities of local development, automated testing, and formal release. Do not hand every verification to CI.
- State which platforms, toolchains, and feature combinations CI/CD must cover.
- Prefer existing build, test, packaging, and platform tools; do not reimplement what they already provide.
- Manage dedicated scripts and configuration centrally; avoid scattering several overlapping automation directories around the repository.
- Add build configuration, release artifacts, or automation stages only when the project genuinely needs them. Avoid building elaborate distribution infrastructure ahead of time.
- For projects that involve building, installing, and distributing, verify that real external consumers can use the installed artifact.
