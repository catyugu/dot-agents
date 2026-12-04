# Model and geometry

Parameters carry every dimension, and the geometry is built from those parameters with 2D/3D primitives, a work plane, and the derived features Extrude, Revolve, Array and the booleans.

## Model parameters and units

A parameter is the only place a physical dimension is written; geometry, physics, materials and mesh then reference it by name.

```java
Model model = ModelUtil.create("Model");
String comp = "comp1";
model.param().set("L", "1[m]", "plate side");
model.param().set("sigma", "5.998e7[S/m]", "electric conductivity");
model.param().set("V0", "1[V]", "applied voltage");
model.param().set("Q0", "sigma*(V0/L)^2", "volumetric Joule heat");

model.component().create(comp, true);
model.component(comp).geom().create("geom1", 2);
model.component(comp).geom("geom1").create("sq1", "Square");
model.component(comp).geom("geom1").feature("sq1").set("size", "L");
model.component(comp).geom("geom1").feature("sq1").set("pos", new String[] {"-L/2", "-L/2"});
```

- `model.param().set(name, value, description)`: the value is an expression string carrying its unit in brackets, the third argument is free-text description.
- An expression may reference other parameters (`Q0` above); the reference is by name in any property that accepts an expression (`"L"`, `"-L/2"`, `"h_conv"`, `"0.01[m]"`).
- The `double` / `double[]` overloads of `set` carry no unit and are read in the geometry base unit (metres); use the `String` form for anything parameterized.
- Name collision rule: a parameter must not take the exact name of a COMSOL built-in variable or a physics feature. `h` fails the solve outright with "Duplicate parameter/variable name. Variable: h"; `h_mesh` fails the same way at "Compile Equations" (a reserved mesh name), not at `param().set()`. A name that collides with a physics variable or feature (`rho`, `Cp`) instead resolves to **0**. The collision is exact-name, not prefix: the suffixed `h_conv`, `h_b`, `rho_val`, `Cp_val`, `k_fin` are safe, and the cases use them.

Evidence: `examples/analytic/EcSquareStationary.java` (`h_conv`), `examples/analytic/TRingTransient.java` (`rho_val`/`Cp_val`); fuse probe (`h_mesh` collision); COMSOL 6.2, 2026-12-04.

## 2D primitives: Square, Rectangle, Circle

A 2D sequence (`geom().create(tag, 2)`) is built from `Square`, `Rectangle` and `Circle`; `Block` is 3D-only, so the 3D primitives need `geom().create(tag, 3)`.

```java
model.component(comp).geom().create("geom1", 2);

model.component(comp).geom("geom1").create("sq1", "Square");
model.component(comp).geom("geom1").feature("sq1").set("size", "L");
model.component(comp).geom("geom1").feature("sq1").set("pos", new String[] {"-L/2", "-L/2"});

model.component(comp).geom("geom1").create("r1", "Rectangle");
model.component(comp).geom("geom1").feature("r1").set("size", new String[] {"L", "h_b"});
model.component(comp).geom("geom1").feature("r1").set("pos", new String[] {"-L/2", "-h_b/2"});
model.component(comp).geom("geom1").create("c1", "Circle");
model.component(comp).geom("geom1").feature("c1").set("r", "r_out");
model.component(comp).geom("geom1").feature("c1").set("pos", new String[] {"0", "0"});
model.component(comp).geom("geom1").run();
```

| Feature     | Size key                         | `pos` anchor      |
| ----------- | -------------------------------- | ----------------- |
| `Square`    | `size`, scalar side length       | lower-left corner |
| `Rectangle` | `size`, 2-vector (width, height) | lower-left corner |
| `Circle`    | `r`, scalar radius               | centre            |

- `Square.size` is a scalar, not a vector; a vector raises "Expected a finite real number, Expected unit is: m".
- `pos` is never the centre for `Square`/`Rectangle`: a square centred on the origin is `size="L"` plus `pos={"-L/2","-L/2"}`.
- `Circle` has no `size` key at all; radius is `r`. A `Circle` pair plus `Difference` gives an annulus.

Evidence: the scalar `size` rejection and the `Rectangle` construction measured on 6.2, 2026-12-04; `examples/analytic/TRingTransient.java` (`Circle` annulus).

## 3D primitives: Block, Cylinder

A 3D sequence (`geom().create(tag, 3)`) is built from `Block` and `Cylinder`; both take 3-vector positions and both accept parameter expressions.

```java
model.component(comp).geom().create("geom1", 3);

model.component(comp).geom("geom1").create("blk1", "Block");
model.component(comp).geom("geom1").feature("blk1").set("pos", new double[] {0, 0, 0});
model.component(comp).geom("geom1").feature("blk1").set("size", new String[] {"W", "W", "t"});
model.component(comp).geom("geom1").create("cyl1", "Cylinder");
model.component(comp).geom("geom1").feature("cyl1").set("r", "a");
model.component(comp).geom("geom1").feature("cyl1").set("h", "t");
model.component(comp).geom("geom1").feature("cyl1").set("pos", new double[] {0, 0, 0});
model.component(comp).geom("geom1").feature("cyl1").set("axis", new String[] {"0", "0", "1"});
model.component(comp).geom("geom1").run();
```

| Feature    | Size keys            | `pos` anchor                        | Extra            |
| ---------- | -------------------- | ----------------------------------- | ---------------- |
| `Block`    | `size`, 3-vector     | corner; centre with `base="center"` | `base`           |
| `Cylinder` | `r` and `h`, scalars | centre of the base face             | `axis`, 3-vector |

- With `base` unset, `pos` is the block corner: `pos {0,0,0}` with `size {W,W,t}` covers x,y in [0,W] and z in [0,t].
- `base="center"` moves the anchor to the block centre, which is how a centred periodic unit cell is built.
- `Cylinder` takes scalars `r` and `h` (not a `size` vector); the axis defaults to +z and `axis` reorients it, e.g. `{"1","0","0"}` for a bolt along x.

Evidence: `examples/analytic/SmPlateHoleStationary.java` (corner anchor, base-face position), `examples/analytic/EmwSlabSweepFrequency.java` (`base="center"`), `examples/physical/EcTSmBusbarStationary.java` (`axis`), COMSOL 6.2.

## WorkPlane with a nested 2D sequence

A `WorkPlane` is a feature of the 3D sequence whose sketch is a complete 2D geometry sequence of its own.

```java
GeomSequence geom = model.component(comp).geom("geom1");
geom.create("wp1", "WorkPlane");
geom.feature("wp1").set("quickplane", "xz");
GeomSequence plane = geom.feature("wp1").geom();
plane.create("r1", "Rectangle");
plane.feature("r1").set("size", new String[] {"L", "H"});
plane.create("r2", "Rectangle");
plane.feature("r2").set("size", new String[] {"L-tbb", "H-tbb"});
plane.create("dif1", "Difference");
plane.feature("dif1").selection("input").set(new String[] {"r1"});
plane.feature("dif1").selection("input2").set(new String[] {"r2"});
plane.create("fil1", "Fillet");
plane.feature("fil1").selection("point").set("dif1(1)", new int[] {3});
plane.feature("fil1").set("radius", "tbb");
plane.run();
```

- `quickplane` fixes the plane orientation without a coordinate-system node; `"xz"` is the case-validated value, and `"xy"` is validated by the fuse probe. For a centred extrusion, `set("quickz", "-t/2")` offsets an `xy` plane along its normal, so the swept solid spans z=[-t/2, t/2] instead of starting at z=0; the offset is a plane-coordinate expression.
- `feature("wp1").geom()` returns the inner `GeomSequence`; `create`, `feature`, `selection` and `run` behave exactly as in a 2D geometry, and the inner sequence needs its own `run()` before Extrude or Revolve consumes the plane.
- A feature that consumes a boolean result names it with a `(1)` suffix: `selection("point").set("dif1(1)", new int[] {3})`. A fillet applied to a previous fillet uses `"fil1(1)"` in the same way.
- `selection("point")` is the vertex selection of a sketch feature; the dimension is implicit in the selection name (`point`, `edge`, `boundary`, `domain`), not passed as an argument.
- The point ids are the sketch's vertex ids. The busbar rounds a re-entrant corner with explicit ids; the inner work-plane sequence cannot be queried for them before the 3D geometry is finalized (`getVertexCoord`/`getNFaces` throw "no finalized geometry"; see geometry-selection.md), so a symmetric multi-corner fillet needs explicit ids or a primitive construction.

Evidence: `examples/physical/EcTSmBusbarStationary.java` (sketch, Difference, two chained fillets); fuse probe (`quickplane="xy"` + `quickz` centring; inner-sequence topology query fails); COMSOL 6.2, 2026-12-04.

## Extrude a work plane into 3D

`Extrude` turns one work plane into a solid by sweeping it along the plane normal.

```java
model.component(comp).geom("geom1").create("ext1", "Extrude");
model.component(comp).geom("geom1").feature("ext1").selection("input").set(new String[] {"wp1"});
model.component(comp).geom("geom1").feature("ext1").set("distance", "wbb");
model.component(comp).geom("geom1").run("ext1");
```

- The input is the work-plane tag itself, not an object created inside the sketch.
- `distance` is the sweep depth along the plane normal and accepts a parameter expression.
- `geom.run("ext1")` builds only that feature, which is how the extruded body becomes available to the following features while the rest of the sequence is built later by `geom.run()`.
- The sweep starts at the work plane, not at the global origin; offset the plane first (`quickz` for `xy`) when the solid must be centred on the axis.

Evidence: `examples/physical/EcTSmBusbarStationary.java` (L-section extruded to the busbar width); fuse probe (`quickz`-centred 1 mm extrusion); COMSOL 6.2, 2026-12-04.

## Revolve a work-plane sketch

`Revolve` sweeps a 2D cross-section on a work plane around an axis into a 3D solid.

```java
model.component(comp).geom("geom1").create("rev1", "Revolve");
model.component(comp).geom("geom1").feature("rev1").set("revolvefrom", "workplane");
model.component(comp).geom("geom1").feature("rev1").set("workplane", "wp1");
model.component(comp).geom("geom1").feature("rev1").selection("input").set(new String[] {"wp1"});
model.component(comp).geom("geom1").feature("rev1").set("angtype", "full");
```

- `revolvefrom="workplane"` selects the input mode, `workplane="wp1"` names the plane, and `selection("input")` repeats the same tag; all three are required together.
- `angtype="full"` is a 360 degree revolution; the cases use only the full form.
- A rectangle that starts at r > 0 in an xz sketch revolves into a hollow shell, so the section must be drawn between the inner and outer radius.

Evidence: `ProbeSuite` (`geometry.revolve`); COMSOL 6.2.

## Array and the required Union

`Array` replicates one input body linearly, and the copies are separate bodies until a `Union` merges them.

```java
model.component(comp).geom("geom1").create("arr1", "Array");
model.component(comp).geom("geom1").feature("arr1").selection("input").set(new String[] {"fin1"});
model.component(comp).geom("geom1").feature("arr1").set("size", new String[] {"5", "1", "1"});
model.component(comp).geom("geom1").feature("arr1").set("displ", new String[] {"pitch[m]", "0", "0"});

model.component(comp).geom("geom1").create("uni1", "Union");
model.component(comp).geom("geom1").feature("uni1").selection("input").set(new String[] {"base", "arr1"});
```

- `size` is a 3-vector of copy counts written as strings; `"1"` means no repetition on that axis.
- `displ` is a 3-vector of per-copy offsets as expression strings with units, so the pitch can be a parameter.
- The arrayed copies are disjoint: three copies produce three separate domains (probe `geometry.array`). A conduction, heat or structural model needs them merged with a `Union` before meshing, otherwise the bodies do not share a node.
- `Union` with the default `intbnd="on"` keeps the internal interfaces, so the merged solid still exposes one domain per original body for material assignment.

Evidence: `ProbeSuite` (`geometry.array`); COMSOL 6.2.

## Difference and Union

`Difference` subtracts one feature's objects from another; the minuend is `selection("input")` and the subtrahend is `selection("input2")`.

```java
model.component(comp).geom("geom1").create("diff1", "Difference");
model.component(comp).geom("geom1").feature("diff1").selection("input").set(new String[] {"cyl_out"});
model.component(comp).geom("geom1").feature("diff1").selection("input2").set(new String[] {"cyl_rm"});

model.component(comp).geom("geom1").create("uni1", "Union");
model.component(comp).geom("geom1").feature("uni1").selection("input").set(new String[] {"rev1", "rev2"});
```

- Both selections take geometry feature tags as a `String[]`; there is no `subtract` property on the geometry `Difference` (that key belongs to the selection `Difference` described in `selections.md`).
- The call form is dimension-independent: circle minus circle gives a 2D annulus, cylinder minus cylinder gives a 3D tube.
- A boolean splits each original face into several patches (a cylinder-minus-cylinder leaves four wall patches per cylindrical surface), so a boundary condition must collect every patch; select natively per `selections.md` or probe per `geometry-selection.md`, never one first match.
- `Union` merges bodies rather than erasing interfaces: its `intbnd` default is `on`, read back from a freshly created feature (see `api-evidence.md`).
- `intbnd="off"` dissolves the seams between touching bodies so the union becomes one domain; the fuse's plate plus four transition patches went from 7 domains by default to 1 with `off`. Use it when the members are one material region; keep the default when the internal interfaces are material boundaries.

Evidence: `examples/analytic/TRingTransient.java` (circle minus circle); fuse probe (7 domains -> 1 with `intbnd="off"`); COMSOL 6.2, 2026-12-04.

## Entity dimension convention

The third argument of `physics().create(tag, type, dim)` is the entity kind in the component's own geometry dimension, and it differs between 2D and 3D models.

```java
// 2D component: a boundary is an edge (1), a domain is a face (2)
model.component(comp).physics("ht").create("temp_in", "TemperatureBoundary", 1);
model.component(comp).physics("sm").create("fix1", "Fixed", 1);
// 3D component: a boundary is a face (2), a domain is a volume (3)
model.component(comp).physics("ht").create("hf_out", "HeatFluxBoundary", 2);
model.component(comp).physics("solid").create("rms1", "RigidMotionSuppression", 3);
```

| Component | Boundary feature | Domain feature |
| --------- | ---------------- | -------------- |
| 2D        | 1 (edge)         | 2 (face)       |
| 3D        | 2 (face)         | 3 (volume)     |

- The same feature type takes a different dimension per model: `HeatFluxBoundary` is 1 in `TRingTransient` and 2 in `EcTSmCubeTransient`.
- The numbering is entity kind, not a global count: edge = 1, face = 2, volume = 3, vertex = 0.
- Constraint features follow the same rule: `Fixed` and `Roller` are boundary features (1 in 2D, 2 in 3D) while `RigidMotionSuppression` is a domain feature (3 in 3D).
- A wrong dimension either fails at creation or leaves the feature selecting nothing; check the entity count as described in `selections.md`.

Evidence: `examples/analytic/TRingTransient.java` (2D: 1 and 2), `examples/analytic/EcTSmCubeTransient.java` (3D: 2), `examples/analytic/SmPlateHoleStationary.java` (3D: 3); COMSOL 6.2.
