---
name: autocomsol
description: Design, write, and validate COMSOL Multiphysics Java models for comsolcompile and comsolbatch. Use when creating or editing a COMSOL Java simulation, choosing physics interfaces, boundary conditions, or material properties (electric currents, electrostatics, heat transfer, solid mechanics, electric-thermal and electric-thermal-structural couplings, frequency-domain electromagnetic waves), building 2D/3D geometry, defining selections, setting up meshes, studies, solver options or exports, or deciding how to validate a result numerically.
---

# AutoCOMSOL

A knowledge base for driving COMSOL from its native Java API. The model should
open in COMSOL Desktop, stay editable, and be parameterized by COMSOL itself —
not by the Java program that built it.

## Workflow

1. Resolve the request into geometry, materials, physics, boundary conditions,
   study type, outputs, and acceptance criteria.
2. Before using a capability, read its reference topic (routing below), not a
   whole case. The bundled cases are composition examples.
3. Prefer native COMSOL mechanisms: named selections over classified entity
   numbers, model parameters over Java constants, COMSOL derived values over
   CSV post-processing. Probe geometry only for what native selections cannot
   express.
4. For an API string that is not in the references, validate it at the lowest
   cost that removes the uncertainty: start with the Java COMSOL itself
   generates (Model File for Java, Record Code/Method), then a jar listing for
   existence, an official `.mph` for the exact string, and a small probe for
   behavior. `references/api-evidence.md` holds the order and the fallbacks.
5. Verify numerically at the level the claim requires. A clean batch exit does
   not validate a model, and a high-fidelity solve is not needed to validate an
   API choice.

## Reference routing

- Model parameters, geometry primitives, work planes, extrusions, revolves,
  arrays, booleans: `references/model-geometry.md`.
- Named selections, geometry-origin and cumulative selections, binding them to
  physics and materials: `references/selections.md`.
- Entity classification from geometry information (fallback only):
  `references/geometry-selection.md`.
- Materials, property groups, multi-material assignment, nonlinear properties:
  `references/materials.md`.
- Physics interfaces, boundary and load features, variable names, defaults:
  `references/physics.md`.
- Coupling nodes: `references/multiphysics.md`.
- Meshes, local sizing, element order: `references/mesh-discretization.md`.
- Study steps, solver limits, core counts: `references/study-solver.md`.
- Datasets, plot groups, exports: `references/results.md`.
- Compiling, batching, and judging a batch run: `references/execution.md`.
- Acceptance checks and analytical-comparison pitfalls: `references/verification.md`.
- Validating an unknown API string: `references/api-evidence.md`.

## Boundaries

- Do not invent interface names, feature tags, property keys, or enum values.
- Do not keep a second copy of the simulation definition in Java: whatever
  COMSOL can hold — parameter, selection, material, study, solver setting —
  COMSOL holds.
- Do not alter a bundled case to satisfy a different request; copy and adapt it.
- The skill ships no runtime, launcher, installation path, or wrapper script.
