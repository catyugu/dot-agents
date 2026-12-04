# Study and solver configuration

This file covers study step strings, their time and frequency lists, the solver sequences a normal model actually needs, and the measured batch limits.

## Study steps

One study container holds the steps; the step type string is the second argument of `create`.

| Step type string | Tag convention | Key properties                   |
| ---------------- | -------------- | -------------------------------- |
| `Stationary`     | `stat`         | none used by the reference cases |
| `Transient`      | `time`         | `tlist`                          |
| `Eigenfrequency` | `eig`          | `neigsactive`, `neigs`           |
| `Frequency`      | `freq`         | `plist`, `punit`                 |

```java
// steady
model.study().create("std1");
model.study("std1").create("stat", "Stationary");
model.study("std1").run();

// time dependent: the step string is Transient, not TimeDependent
model.study().create("std2");
model.study("std2").create("time", "Transient");
model.study("std2").run();
```

- `TimeDependent` is not a registered step type; the transient step is `Transient`.
- The tag is free and only has to be unique inside its study; the reference cases use `stat`, `time`, `eig`, `freq`.
- Study creation comes after geometry, materials, physics and mesh in every case; nothing in the study creates or rebuilds those.

Evidence: EcSquareStationary, TRingTransient, SmCantileverEigenfrequency, EmwSlabSweepFrequency, COMSOL 6.2.

## Stationary step

A steady model needs the step and nothing else: the default solver sequence, the solver and the solution dataset all come from `run()`.

```java
model.component("comp1").mesh("mesh1").run();
model.study().create("std1");
model.study("std1").create("stat", "Stationary");
model.study("std1").run();
```

- No property is written on a `Stationary` step in any reference case; creating it and running it is the whole configuration.
- Every reference case builds the mesh explicitly with `mesh("mesh1").run()` before the study; none relies on the study to mesh.
- `run()` assembles, solves and stores the solution dataset that later plot groups and exports bind as `dset1` (results.md).
- The nonlinear material case runs on the same step with no extra configuration: a temperature-dependent conductivity is solved by the step as created (`TmSlabNonlinear`).

Evidence: EcSquareStationary, TmSlabNonlinear (nonlinear material on a plain Stationary step), EcTSmBusbarStationary (three physics on one step), COMSOL 6.2.

## Study type by case

The study type follows the physics question, not the module.

| Study type       | Cases                                                                                                    |
| ---------------- | -------------------------------------------------------------------------------------------------------- |
| `Stationary`     | EcSquareStationary, EcTCylinderStationary, TmSlabNonlinear, SmPlateHoleStationary, EcTSmBusbarStationary |
| `Transient`      | TRingTransient, EcTSmCubeTransient                                                                       |
| `Eigenfrequency` | SmCantileverEigenfrequency                                                                               |
| `Frequency`      | EmwSlabSweepFrequency                                                                                    |

- Structurally identical models differ only in the step: the electro-thermal cylinder is `Stationary`, the electro-thermal-structural cube is `Transient`.

Evidence: the registered cases in the reference examples, COMSOL 6.2.

## Time list (`tlist`)

The transient step writes its output times as one multi-segment `range` string.

```java
model.study("std1").create("time", "Transient");
model.study("std1").feature("time").set("tlist",
        "range(0,100[s],500[s]) range(1000,1000,2000[s]) range(4000,2000,6000[s])");
model.study("std1").createAutoSequences("time");
model.study("std1").run();
```

- Segments are concatenated with spaces; each `range(start, step, end)` may carry units, and the unit may be written once per segment (`range(1000,1000,2000[s])`).
- Segments must not overlap. A time contained in two segments is solved and stored twice: `EvalGlobal` returns a duplicate column and a `Data` export repeats the whole expression block, so the same instant appears as two column groups. Start each segment one step after the previous one's last value.
- The step grows from 100 s at the start to 2000 s at the end, which keeps the output small where the field changes slowly.
- The time list is the first lever when a transient solve times out (see the solver limits below), together with the mesh.

Evidence: EcTSmCubeTransient (three segments, 10 stored steps), TRingTransient (two segments), the duplicated column block seen on the earlier five-segment cube list, COMSOL 6.2, 2026-12-04.

## Frequency list (`plist`, `punit`)

The frequency step sweeps a range given in the unit named by `punit`.

```java
model.study().create("std1");
model.study("std1").create("freq", "Frequency");
model.study("std1").feature("freq").set("plist", "range(f_min,f_step,f_max)");
model.study("std1").feature("freq").set("punit", "GHz");
model.study("std1").run();
```

- `plist` is an expression string, so parameters and their units enter directly; `f_min`/`f_step`/`f_max` stay in the parameter table.
- `punit` is the unit of the list (`GHz` here) and must match what the reader of the exported CSV expects.
- Every frequency produces its own solution in the dataset, so a `Data` export of that dataset covers all of them (results.md).

Evidence: EmwSlabSweepFrequency (2-3 GHz, 0.1 GHz step, Fabry-Perot comparison at every frequency), COMSOL 6.2.

## Eigenfrequency count (`neigsactive`, `neigs`)

The number of requested modes is set by a pair of keys, and `neigsactive` is an on/off switch.

```java
model.study("std1").create("eig", "Eigenfrequency");
model.study("std1").feature("eig").set("neigsactive", "on");
model.study("std1").feature("eig").set("neigs", "4");
model.study("std1").run();
```

- `neigsactive` takes `"on"` or `"off"`; `"log"` is rejected.
- Write both keys: the reference case writes the pair to fix the mode count at four.
- Read the mode frequencies through a `PlotGroup1D` + `Global` plot of `freq`, not from the solver log (results.md).

Evidence: SmCantileverEigenfrequency (four modes, degenerate first bending pair), COMSOL 6.2.

## Solver sequences: `createAutoSequences`

`study.run()` builds and solves the sequence it needs; an explicit solver sequence is optional for a normal model.

```java
model.study().create("std1");
model.study("std1").create("stat", "Stationary");
model.study("std1").createAutoSequences("stat");   // returns; no sol1 appears
model.study("std1").run();                         // solves anyway
```

- `createAutoSequences("stat")` is a silent no-op: the call returns without adding any solver sequence, no `sol1` node appears, and nothing is reported.
- `createAutoSequences("all")` does materialize `sol1`.
- Because `study.run()` is sufficient, the reference cases that call `createAutoSequences("stat")` or `("time")` before `run()` solve correctly either way; never depend on a `sol1` tag being present.
- A hand-built solver sequence is only needed when a solver setting cannot be expressed on the study step.

Evidence: solver-tree probe over the `createAutoSequences` argument variants, plus the reference cases that all solve through `study.run()`; COMSOL 6.2.

## Batch core count (`-np`)

The solver core count is a mandatory explicit integer.

```text
comsolbatch -inputfile EcSquareStationary.class -outputfile out.mph -batchlog batch.log -stoptime 600 -np 8 EcSquareStationary.mph field.csv
```

- `-np` must be a number; any other value (`-np auto`) is turned into an invalid JVM option `-XX:ParallelGCThreads=<value>`, the process dies before writing a batch log, and the failure surfaces as a misleading "export missing".
- The lab default is `min(8, physical cores)`, overridable with the `COMSOL_NP` environment variable.
- Small cases run slower with more cores; the largest case (`EcTSmCubeTransient`) takes roughly 150-170 s at 8 cores.
- `-stoptime <seconds>` bounds the wall time of one batch invocation; the lab runner uses 600 s.
- Cases run one at a time, because the largest needs about 4 GB resident memory and parallel cases would contend for it.

Evidence: lab batch runner measurements on COMSOL 6.2 (core-count comparison across the registered cases, EcTSmCubeTransient at 8 cores).

## Solver memory and time limits

`comsolbatch.ini` pins the Java heap at 2 GB.

```text
# <COMSOL root>/bin/win64/comsolbatch.ini
-Xmx2g
```

- The heap is fixed at `-Xmx2g`: a three-field coupled case can exceed it during LU factorization and run out of memory, so such cases stay out of the daily regression.
- The largest case that does run in the sweep peaks near 4 GB resident memory, well above the 2 GB heap.
- On a transient PARDISO timeout, reduce the mesh and the number of time steps rather than raising the limit.
- The batch log carries the out-of-memory and timeout signals; check its flags before trusting a run (execution.md).

Evidence: lab environment notes for the 6.2 installation, EcTSmCubeTransient (LU memory ceiling), transient PARDISO timeout on the transient ring case, COMSOL 6.2.
