# AutoCOMSOL Skill

AutoCOMSOL is a knowledge base for designing and validating COMSOL Multiphysics
Java models that run through `comsolcompile` and `comsolbatch`. Its unit of
knowledge is a short, locally verified recipe — not a complete simulation.

It contains no COMSOL installation, launcher, execution wrapper, dependency, or
binary. The Java models under `references/examples/` are validated references
and composition examples, not a packaged simulation runtime.

## Install

Install the entire `autocomsol` directory as a Codex skill. Its directory name
and the `name` field in `SKILL.md` must remain `autocomsol`.

### From a local checkout

Copy the `autocomsol` subdirectory, not the repository root, into the Codex
skills directory:

```powershell
Copy-Item -Recurse -Force .\autocomsol $env:USERPROFILE\.codex\skills
```

Restart Codex or refresh its installed skills after copying. Invoke it
explicitly with `$autocomsol`, or let Codex select it for COMSOL Java modelling
requests.

### From a Git repository

Clone the repository and run the same command from the clone's root. Keep the
directory contents together; `SKILL.md`, `agents/openai.yaml`, and `references/`
are all required parts of this distribution.

## What it provides

- Reference topics organized by COMSOL model-tree area — model and geometry,
  selections, materials, physics, multiphysics, mesh and discretization,
  study and solver, results, execution, verification — each holding short
  recipes with their non-obvious constraints and validation evidence.
- A selection reference that prefers COMSOL's native selection system and keeps
  geometry probing only as a documented fallback.
- Complete Java examples split by verification strength: `examples/analytic/`
  (closed-form check) and `examples/physical/` (runnability and physical
  reasonableness only).
- A probe protocol for confirming an unverified API string, starting from Java
  that COMSOL itself generated and falling back to jar listings, official models
  and temporary probes.

## Use

Example request:

```text
Use $autocomsol to create a 3D transient electric-thermal COMSOL Java model for a cylindrical conductor with convective cooling, then define an analytical or physics-based validation plan.
```

The skill directs the agent to the reference topic for each capability and to
the closest complete example for composition. Compilation and batch execution
happen in the consuming project's COMSOL environment.

## Scope

The bundled evidence was collected on a local COMSOL 6.2 installation. API names
and availability vary by COMSOL version and licensed modules; confirm unfamiliar
APIs with the target installation before relying on them.
