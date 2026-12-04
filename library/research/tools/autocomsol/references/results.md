# Results, datasets and exports

This file covers plot groups, export type strings and their required properties, the dataset each one binds, and the traps that make an export produce nothing.

## Solution datasets

Every plot group and export binds a dataset by tag; the first solved study supplies `dset1`.

```java
model.result().create("pg1", "PlotGroup1D");
model.result("pg1").set("data", "dset1");
model.result().export().create("data1", "Data");
model.result().export("data1").set("data", "dset1");
```

- `dset1` is the solution dataset of the solved study step; every reference export binds it explicitly with `set("data", "dset1")`.
- A 2D plot group needs a 2D dataset: `PlotGroup2D` fails with "Invalid dataset type" when the bound dataset is 3D.
- A point dataset is `CutPoint3D`; a bare `CutPoint`, and the dataset types `Point` and `Interp`, are rejected with "Operation cannot be created in this context" (see the point-value section below).

Evidence: all reference cases (dataset binding), `ProbeSuite` (`thermal.native_results`, `CutPoint3D`), COMSOL 6.2, 2026-12-04.

## Data export (`Data`)

Writes field values of the bound dataset to a CSV: one row per mesh vertex, coordinates first, then one column per expression.

```java
model.result().export().create("data1", "Data");
model.result().export("data1").set("data", "dset1");
model.result().export("data1").set("filename", csvOut);
model.result().export("data1").set("expr", new String[] {"V", "ec.normJ"});
model.result().export("data1").run();
```

- Three properties: `data`, `filename` and `expr` (a `String[]`); `run()` writes the file.
- The header starts with the coordinate columns (`x,y` or `X,Y`; the case varies, so parse it case-insensitively) and then one column per expression, e.g. `% X,Y,Z,T (K),solid.mises (N/m^2)`; one row per mesh **vertex**. A dataset with several stored solutions repeats the vertex block per solution, with the time or frequency in the block header.
- A `Data` export is **vertex-based**: it does not carry the higher-order mid-edge nodes or quadrature points. A quadrature peak can sit above the nodal maximum (on the fuse, `solid.mises` read 751 MPa at the quadrature point and 661 MPa at the vertices); use a `Maximum` coupling through `EvalGlobal` when the check needs a peak, not the CSV maximum.
- `EvalGlobal.getReal()` has a different layout: one row per expression, one column per evaluation point. Do not reuse the vertex-row parser for it.
- The `expr` names are the validated variable names in physics.md.

Evidence: EcSquareStationary, EcTCylinderStationary, EcTSmCubeTransient (all timesteps); fuse probe (`field.csv` 11925 vertices vs 53350 elements, `solid.mises` 661 MPa nodal vs 751 MPa `maxop`), COMSOL 6.2, 2026-12-04.

## Scalar plots (`PlotGroup1D` with `Global`) and the `Plot` export

Global scalars such as `freq` and the S-parameters are plotted as a 1D global plot and exported as `Plot`.

```java
model.result().create("pg1", "PlotGroup1D");
model.result("pg1").set("data", "dset1");
model.result("pg1").create("glob1", "Global");
model.result("pg1").feature("glob1").set("expr", new String[] {"emw.S11dB", "emw.S21dB"});
model.result("pg1").feature("glob1").set("xdataexpr", "freq");
model.result("pg1").feature("glob1").set("xdataunit", "GHz");
model.result("pg1").run();
model.result().export().create("data1", "Plot");
model.result().export("data1").set("plotgroup", "pg1");
model.result().export("data1").set("filename", csv);
model.result().export("data1").run();
```

- `expr` is a `String[]` of global expressions; `xdataexpr` sets the x axis and `xdataunit` its unit.
- Without `xdataexpr` the default x axis is the mode index, which is what an eigenfrequency export wants.
- A `Global` plot evaluates global expressions: scalars such as `freq`, and coupling operators such as `aveop1(T)`. A bare spatial variable such as `T` is undefined there.
- A `Plot` export takes `plotgroup` and `filename` (no `data`, no `expr`).
- The file is long-format: every row is one `(x, value)` pair, and the expressions are stacked as
  consecutive blocks (all x values of the first expression, then all of the second). A header line
  names the columns, but a block still carries only x and one value, so one expression per file is
  the easy case to parse.
- The reference cases call `result("pg1").run()` before the `Plot` export.

Evidence: EmwSlabSweepFrequency (frequency sweep over 2-3 GHz), SmCantileverEigenfrequency (mode index x axis), the long-format layout measured on an average time series and reproduced through `EvalGlobal` in `EcTSmCubeTransient`, COMSOL 6.2, 2026-12-04.

## Field plots (`PlotGroup3D` with `Surface`) and the `Image` export

A 3D surface plot of a field variable, exported as a bitmap.

```java
model.result().create("pg3", "PlotGroup3D");
model.result("pg3").set("data", "dset1");
model.result("pg3").create("surf1", "Surface");
model.result("pg3").feature("surf1").set("expr", "T");
model.result("pg3").run();
model.result().export().create("img1", "Image");
model.result().export("img1").set("plotgroup", "pg3");
model.result().export("img1").set("filename", imgAbsPath);
model.result().export("img1").run();
```

- A 3D model needs `PlotGroup3D`; a 2D plot group needs a 2D dataset (see above).
- `filename` must be an absolute path for an `Image` export.
- Do not set `size`, `width` or `height`; those properties reject the write.
- `plotgroup` binds the plot group; besides it the reference case sets only `filename`.
- The image is a rendering of the plot group, so the field expression lives on the `Surface` feature, not on the export.

Evidence: TFinArrayStationary (PNG of the fin-array temperature field), COMSOL 6.2.

## Mesh export (`Mesh`)

Writes the mesh of the bound dataset as `.mphtxt`, with element order taken from the geometry shape order.

```java
model.component("comp1").sorder("quadratic");
model.result().export().create("mesh1", "Mesh");
model.result().export("mesh1").set("data", "dset1");
model.result().export("mesh1").set("filename", meshOut);
model.result().export("mesh1").run();
```

- A `Mesh` export silently writes nothing when the model has no solved dataset: `run()` raises no exception and no file appears. Run the study first.
- The property set is `data` plus `filename`; the reference case writes only those two.
- Element order comes from `component().sorder(...)` (`"automatic"` default, or `"linear"`, `"quadratic"`, `"cubic"`, `"quartic"`), not from the export.
- `sorder("automatic")` and `sorder("quadratic")` both export second-order geometry elements on curved geometry; `sorder("linear")` exports first-order ones.
- Purely planar geometry stays linear even with `sorder("quadratic")`; `cubic` and `quartic` still export P2 — the mesh export caps at second order.
- Numeric strings are rejected by `sorder` ("Invalid geometry shape function").

Evidence: EcHollowCylinderStationary, COMSOL 6.2.

## `.mphtxt` block structure

Each element block announces its node count and name, then lists one node-index line per element.

```text
<npe> <name> # type name
# number of vertices per element
# number of elements
# Elements
```

| Block    | Header lines                                                 | Content                                                            |
| -------- | ------------------------------------------------------------ | ------------------------------------------------------------------ |
| vertices | `<n> # number of mesh vertices`, `# Mesh vertex coordinates` | one coordinate line per vertex                                     |
| elements | `<npe> <name> # type name`                                   | the three header lines above, then one node-index line per element |

- Nodes per element: `vtx` 1, `edg` 2, `edg2` 3, `tri` 3, `tri2` 6, `tet` 4, `tet2` 10.
- Second-order mid nodes follow the corner nodes; for `tri2` the order is corners 0,1,2 and then the mids of edges (0,1), (1,2), (2,0).
- The curvature check uses the mid nodes against the analytic surface, not the corner nodes: on `EcHollowCylinderStationary` every mid node lies on r = r_in or r = r_out.

Evidence: EcHollowCylinderStationary (`.mphtxt` read offline), COMSOL 6.2.

## Native averages, integrals and point values

A coupling operator plus an evaluation node returns a number in batch; the equivalent derived-value
node builds and saves but does not return its value.

```java
// Before study().run(): the couplings the evaluation will resolve.
model.component("comp1").cpl().create("aveop1", "Average");
model.component("comp1").cpl("aveop1").selection().named("geom1_blk1_dom");
model.component("comp1").cpl().create("intop1", "Integration");
model.component("comp1").cpl("intop1").selection().named("geom1_blk1_dom");
model.study("std1").run();

// After the solve: one global table holds every expression.
model.result().numerical().create("gev1", "EvalGlobal");
model.result().numerical("gev1").set("data", "dset1");
model.result().numerical("gev1").set("expr",
        new String[] {"aveop1(T)", "intop1(T)", "intop1(1)"});
model.result().numerical("gev1").run();
double[][] table = model.result().numerical("gev1").getReal();
```

- The two blocks are different phases. The couplings must exist before `study().run()`: `EvalGlobal`
  resolves the operator from the solved model state, and a coupling added afterwards fails with
  "Unknown function or operator". The evaluation node is created after the solve.
- `Average` and `Integration` are separate component couplings (`cpl()`), each created and bound on
  its own; averaging does not integrate. Bind them to a named selection or explicit ids.
  `aveop1(T)` is a volume average, `intop1(T)` the volume integral and `intop1(1)` the volume.
- The same operators on a **boundary** selection average/integrate over that boundary; the
  selection dimension decides. `intop_conv(h_conv*(T-T_amb))` is a convective heat-loss rate and
  `intop_conv(1)` the wetted area; this is how a steady energy balance is closed.
- `Maximum` is a component coupling as well; bind it to a domain or boundary and evaluate
  `maxop1(T)` through `EvalGlobal`. It returns a value in batch where `AvVolume`/`IntVolume` return
  zero. The result is the maximum over the operator's entity set, not necessarily the continuous
  field maximum (the fuse centre read 0.002 K above `maxop`), so report the point and the operator
  value together.
- `geom1_blk1_dom` is the selection a geometry feature publishes (`selresult`), not a tag chosen at
  the call site; an own box or explicit selection has to be created first (selections.md).
- `getReal()` is expression-major: one row per expression, one column per evaluation point. A
  stationary run returns `n x 1`; a transient run returns one column per stored time step.
- Recover the time values as another expression (`"t"`) instead of assuming the step order.
- `AvVolume`, `IntVolume`, `AvSurface` and `IntSurface` accept `data` and `expr`, run without an
  error, and return zeros from `getReal()` in batch. Do not use them as a result path.

A point value needs a point dataset; the evaluation node has no coordinate property of its own.

```java
model.result().dataset().create("cpt1", "CutPoint3D");
model.result().dataset("cpt1").set("pointx", 0.05);
model.result().dataset("cpt1").set("pointy", 0.05);
model.result().dataset("cpt1").set("pointz", 0.05);

model.result().numerical().create("pt1", "EvalPoint");
model.result().numerical("pt1").set("data", "cpt1");
model.result().numerical("pt1").set("expr", new String[] {"T"});
model.result().numerical("pt1").run();
```

- `EvalPoint` reads its location from the dataset it is bound to; `coord` on the evaluation node is
  not a property.
- `CutPoint3D` and `Grid3D` are creatable as datasets here; `Point` and `Interp` are rejected with
  "Operation cannot be created in this context".
- For a time series, read the `EvalGlobal` table as above, or add a `PlotGroup1D` with a `Global`
  feature and export it as `Plot` (see the `Plot` export section above).

Evidence: `ProbeSuite` (`thermal.native_results`: convective face average 323.15 K, volume average
348.15 K, integral 0.34815 K\*m^3, volume 0.001 m^3, centre point 348.15 K on a linear field),
`EcTSmCubeTransient` (native transient averages), fuse probe (`intop_conv` boundary energy balance,
`maxop_dom(solid.mises)` 751 MPa), COMSOL 6.2, 2026-12-04.

## Export type and property map

| Export type string | Required properties              | Writes                                           |
| ------------------ | -------------------------------- | ------------------------------------------------ |
| `Data`             | `data`, `filename`, `expr`       | field values per mesh node                       |
| `Plot`             | `plotgroup`, `filename`          | long-format `(x, value)` rows of a 1D plot group |
| `Image`            | `plotgroup`, absolute `filename` | a rendered image of the plot group               |
| `Mesh`             | `data`, `filename`               | `.mphtxt` mesh; needs a solved dataset           |

- All four types are created through `result().export().create(tag, type)` and written with `run()`.
- `Image` and `Plot` bind a plot group; `Data` and `Mesh` bind a dataset.
- Acceptance checks on the exported files are in verification.md.

Evidence: the export nodes of all reference cases, COMSOL 6.2.
