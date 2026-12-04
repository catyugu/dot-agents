# Selections

Bind physics features and materials to **named selections**, not to entity numbers.
A selection is created once, carries the modeling intent (a plane, a cylinder wall, the
domains produced by one geometry feature), survives geometry edits, and stays readable in
COMSOL Desktop.

Entity numbers are an implementation detail: they change when a boolean splits a face, when
an array is unioned, or when a feature is inserted upstream.

## Create and bind

```java
SelectionFeature hot = model.component("comp1").selection().create("hot", "Box");
hot.set("entitydim", "1");
hot.set("xmin", "0"); hot.set("xmax", "0");
hot.set("ymin", "-1"); hot.set("ymax", "1");
hot.set("condition", "inside");

model.component("comp1").physics("ht").create("temp", "TemperatureBoundary", 1);
model.component("comp1").physics("ht").feature("temp").selection().named("hot");
model.component("comp1").material("mat1").selection().named("core");
```

- `named(tag)` both writes and reads the binding; `entities()` then reports what the
  selection actually resolved to.
- Dimension belongs to the feature (`create(tag, type, dim)`), not to the selection.
- A named selection must be created before the physics or material that references it.

## Spatial selections

| Type       | Entity selector    | Key properties                                                  |
| ---------- | ------------------ | --------------------------------------------------------------- |
| `Box`      | axis-aligned box   | `entitydim`, `xmin/xmax`, `ymin/ymax`, `zmin/zmax`, `condition` |
| `Ball`     | sphere             | `entitydim`, `posx/posy/posz`, `r`, `condition`                 |
| `Cylinder` | finite cylinder    | `entitydim`, `pos` (3), `axis` (3), `r`, `top`, `bottom`        |
| `Disk`     | 2D disk or annulus | `entitydim`, `pos` (2), `r`, `rin`                              |

A `Cylinder` shell (`rin` set) selects the wall **and** any cap whose rim lies on the wall
radius. On a coaxial two-material cylinder the wall selection returned four wall patches plus
the two annular end faces; subtract a union of the end-face boxes (`Difference`) to leave the
wall alone. A `Ball` around an inner circle plus its `Complement` is a compact way to split a 2D
annulus boundary into inner and outer walls.

`entitydim` is 3 for domains, 2 for boundaries, 1 for edges, 0 for points.

`condition` accepts `intersects`, `inside`, `somevertex`, `allvertices`; the default is
`intersects`.

- A **planar boundary** needs a degenerate box plus `condition="inside"`. With the default
  `intersects`, a box at `x=0` also captures every side face that touches that plane along an
  edge: five faces instead of one.
- A **curved wall** needs no radius test: span the quadrant it occupies (`0..a` in x and y,
  `0..t` in z) with `condition="inside"`. The wall is entirely inside that box, while every
  other face of the same solid runs past it, so exactly one face is selected and the selection
  survives edits upstream of the hole (`SmPlateHoleStationary`).
- Coordinates are compared with floating-point tolerance from the geometry kernel. Give the
  box a thin band around the plane (`xmin = x - 1e-6`, `xmax = x + 1e-6`, `condition="inside"`);
  a zero-thickness box at a face whose coordinate is stored a few ulps off selects nothing.
- Both failure modes are silent: the model still solves, with the boundary condition on the
  wrong set of entities or on none.
- A spatial selection re-evaluates against the current geometry: after changing a parameter and
  re-running the geometry, `entities()` reports the new set and a physics or material feature bound
  by name follows it. Write the parameter in the box (`xmax = "c"`), not the number, or the
  selection keeps pointing at the old coordinate.

Evidence: `examples/analytic/SmPlateHoleStationary.java` (`Box`/`inside` on a symmetry plane, on
the dowel-free plate edge and on the hole quadrant), `examples/analytic/EcTCylinderStationary.java`
(`Cylinder` shell plus cap subtraction), `examples/analytic/EmwSlabSweepFrequency.java` (plane
pairs), `examples/analytic/TRingTransient.java` (`Ball` plus `Complement`), `ProbeSuite`
(`selection.parameter_change`: a parameterized box still selects the rebuilt edge, the same box
written with the old number selects nothing); COMSOL 6.2, 2026-12-04.

## Topological and set selections

| Type           | Purpose                                           | Key properties                                |
| -------------- | ------------------------------------------------- | --------------------------------------------- |
| `Adjacent`     | boundaries of a domain set (interior or exterior) | `entitydim` (input dim), `outputdim`, `input` |
| `Union`        | merge selections                                  | `entitydim`, `input`                          |
| `Intersection` | combine criteria (plane inside a domain set)      | `entitydim`, `input`                          |
| `Difference`   | subtract selections                               | `entitydim`, `add`, `subtract`                |
| `Complement`   | everything except a selection                     | `entitydim`, `input`                          |
| `Explicit`     | a hand-picked entity list                         | `geom("geom1", dim).set(int[])`               |

`Adjacent` carries `exterior` and `interior` switches (values `on`/`off`): use
`exterior="on"`, `interior="off"` to get only the outer boundary of a domain set, which is what a
convection or radiation boundary wants.

`input`, `add`, and `subtract` take selection tags as a string array. They cannot reference a
geometry feature tag.

`Explicit` is the fallback for a list that no spatial or topological criterion can express; it
is the only selection whose meaning depends on entity numbering.

## Geometry-origin selections

A geometry feature can publish the entities it created, which is the reliable way to assign
materials after a boolean chain:

```java
model.component("comp1").geom("geom1").feature("blk1").set("selresult", "on");
model.component("comp1").geom("geom1").feature("blk1").set("selresultshow", "all");
model.component("comp1").geom("geom1").run();

model.component("comp1").material("mat1").selection().named("geom1_blk1_dom");
```

- `selresult="on"` publishes the feature's entities; `selresultshow` defaults to `dom`, so
  boundary/edge/point selections only appear after `selresultshow="all"`.
- Component tags are `geom1_<feature>_{dom,bnd,edg,pnt}`; the geometry-level list exposes the
  same nodes as `<feature>.dom` and so on.
- Only the entities that the feature itself produced are published. A `Difference` publishes
  the cut body, not the tool.

## Cumulative selections

To track _everything_ built by several features (all bolts, all fins, a work-plane extrusion):

```java
model.component("comp1").geom("geom1").selection().create("csel1", "CumulativeSelection");
model.component("comp1").geom("geom1").feature("cyl1").set("contributeto", "csel1");
model.component("comp1").geom("geom1").feature("cyl2").set("contributeto", "csel1");
model.component("comp1").geom("geom1").run();
model.component("comp1").material("mat2").selection().named("geom1_csel1_dom");
```

- `contributeto` accepts the cumulative tag or `none`; it is set on the contributing features.
- The cumulative node itself is object-level: `csel1` lists objects, while its dimensional
  children `csel1.dom`, `csel1.bnd`, ... hold the entities. Bind with the component tag
  `geom1_csel1_dom`.
- Query entities per object: `geom("geom1").selection("csel1.dom").objects()` and
  `entities(object)`.

## Verify the selection, not just the solve

1. Print `entities()` (component selection) or `objects()` + `entities(obj)` (geometry
   selection) and check dimension and count against the intent.
2. A selection that is empty or too large still produces a converged solve. Pair the count
   check with a small problem that has an analytic answer — for example a 1D conduction slab
   where a convective face must land at the arithmetic mean of the two imposed temperatures.

Both checks are cheap: the count check runs in the probe, the behaviour check on a model with
a few hundred nodes.

## Fallback: geometry probing

When no native selection expresses the criterion — a wall classified by radius under a
non-axis-aligned transform, a face identified by adjacency that the kernel orders differently —
fall back to `GeomInfo` sampling as described in `geometry-selection.md`, then convert the
result to an explicit selection with a name. Do not leave probing in the physics setup.
