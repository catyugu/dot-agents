# Materials

A `Common` material holds property groups (`def` for the standard properties, `Enu` for the elastic model), and its domain selection decides which part of the geometry it covers.

## Create a material and write the def group

The material node is created with the type string `"Common"`, and the standard physical properties live in the property group named `def`.

```java
model.component(comp).material().create("mat1", "Common");
Material mat = model.component(comp).material("mat1");
mat.label("Copper");
mat.propertyGroup("def").set("thermalconductivity", new String[][] {{"k"}});
mat.propertyGroup("def").set("density", new String[][] {{"rho_val"}});
mat.propertyGroup("def").set("heatcapacity", new String[][] {{"Cp_val"}});
```

- `create(tag, "Common")` is the only material type the validated cases use; the tag is what physics, selections and the model tree reference, and `label(...)` only sets the display name.
- Tags are free but follow the role: `mat1` for a single material, `mat_core`/`mat_shell`, `matA`/`matB`, `mat_Cu`/`mat_Ti` when one material per region exists.
- Property values are expressions, so a parameter (`"k"`) and a literal with unit (`"10[W/(m*K)]"`) are both legal, and a parameterized value keeps the saved model re-parameterizable in COMSOL Desktop.
- A material with no `selection()` call covers the whole component; every single-material case relies on this and never selects a domain.

Evidence: `examples/analytic/EcSquareStationary.java`, `ProbeSuite` (literal value in the heat probe); COMSOL 6.2.

## Validated def keys and their value forms

Six property keys are validated in the `def` group; the value form follows the property's arity.

```java
Material mat = model.component(comp).material("mat1");
mat.propertyGroup("def").set("electricconductivity", new String[][] {{"sigma"}});
mat.propertyGroup("def").set("relpermittivity", new String[][] {{"1"}});
mat.propertyGroup("def").set("thermalconductivity", new String[][] {{"k"}});
mat.propertyGroup("def").set("density", new String[][] {{"rho_val"}});
mat.propertyGroup("def").set("heatcapacity", new String[][] {{"Cp_val"}});
mat.propertyGroup("def").set("thermalexpansioncoefficient",
        new String[] {"alpha", "0", "0", "0", "alpha", "0", "0", "0", "alpha"});
```

| Key                           | Physical meaning         | Validated value form                             |
| ----------------------------- | ------------------------ | ------------------------------------------------ |
| `electricconductivity`        | electrical conductivity  | 1x1 `String[][]`                                 |
| `relpermittivity`             | relative permittivity    | 1x1 `String[][]`                                 |
| `thermalconductivity`         | thermal conductivity     | 1x1 `String[][]` or a single expression `String` |
| `density`                     | density                  | 1x1 `String[][]`                                 |
| `heatcapacity`                | specific heat capacity   | 1x1 `String[][]`                                 |
| `thermalexpansioncoefficient` | thermal expansion tensor | flat `String[]` of 9                             |

- A scalar property accepts a 1x1 `String[][]` or a single expression string; the 9-component `thermalexpansioncoefficient` is written as one flat `String[]` in row-major order, `{a,0,0, 0,a,0, 0,0,a}` for isotropic expansion.
- `thermalexpansioncoefficient` is the property the `ThermalExpansion` coupling reads while `alpha_mat` keeps its `from_mat` default, so the expansion of the model is set here and not on the coupling node.
- `relpermittivity` is read by `ConductiveMedia` in addition to `electricconductivity`; every validated electric-current material sets both.
- An electro-thermal model consumes both conductivity keys of the same material: `ElectromagneticHeating` turns `electricconductivity` into the `ec.Qrh` source, and the heat equation reads `thermalconductivity`.
- The density and heat-capacity parameters must not be named `rho`/`Cp`, because those are physics variables and a colliding parameter resolves to 0; the cases use `rho_val`/`Cp_val` (see `model-geometry.md`).

Evidence: `examples/analytic/EcTSmCubeTransient.java` (all six keys), `examples/analytic/EcTCylinderStationary.java`, `examples/analytic/TRingTransient.java` (the `rho_val`/`Cp_val` naming), COMSOL 6.2.

## The Enu material model and lemm1 from_mat

Elastic data is not a `def` key; it is a material model that adds its own property group, and the solid-mechanics material reads it with `from_mat`.

```java
Material mat = model.component(comp).material("mat_Ti");
mat.materialModel().create("Enu", "YoungsModulusAndPoissonsRatio");
mat.propertyGroup("Enu").set("E", new String[][] {{"E_Ti"}});
mat.propertyGroup("Enu").set("nu", new String[][] {{"nu_Ti"}});

model.component(comp).physics("solid").feature("lemm1").set("E_mat", "from_mat");
model.component(comp).physics("solid").feature("lemm1").set("nu_mat", "from_mat");
```

- `materialModel().create(modelTag, modelType)` adds a property group named after the model tag, so the values are written to `propertyGroup("Enu")`, and `def` and `Enu` coexist on the same material: one material then serves a coupled electro-thermal-structural model.
- `E_mat="from_mat"` and `nu_mat="from_mat"` make `lemm1` read E and nu from whichever material covers its domains, which is what makes a per-domain material assignment work.
- The alternative is `E_mat="userdef"` / `nu_mat="userdef"` with `set("E", ...)` and `set("nu", ...)` directly on `lemm1`; then the material carries no elastic data, which the single-material cases use.
- The two sources can be split inside one model: `SmCantileverEigenfrequency` takes `density` from the material (the eigenfrequency needs it) and E and nu from `lemm1` with `userdef`.
- The same material-model pattern carries other physics: `materialModel().create("RefractiveIndex", "RefractiveIndex")` plus `propertyGroup("RefractiveIndex").set("n", flat String[] of 9)`.

Evidence: `examples/physical/EcTSmBusbarStationary.java` (`Enu` plus `from_mat`), `examples/analytic/SmPlateHoleStationary.java` (`userdef` on `lemm1`), `examples/analytic/EmwSlabSweepFrequency.java` (`RefractiveIndex` model), COMSOL 6.2.

## Multi-material assignment

Each material must own a distinct domain set, and the set is either an entity number list or a named selection.

```java
model.component(comp).material().create("matA", "Common");
model.component(comp).material("matA").selection().set(new int[] {domA});
model.component(comp).material("matA").propertyGroup("def").set("thermalconductivity", new String[][] {{"kA"}});

model.component(comp).material().create("matB", "Common");
model.component(comp).material("matB").selection().named("geom1_diff1_dom");
model.component(comp).material("matB").propertyGroup("def").set("thermalconductivity", new String[][] {{"kB"}});
```

- `material.selection().set(int[])` keeps the geometry-dimension selection type; adding `.geom()` or `.geom("geom1", 3)` to a material selection fails with "Selection type not allowed".
- Prefer a geometry-origin selection (`geom1_<feature>_dom`) or a cumulative selection over a hand-written entity number: the material then follows the feature that created the domain (see `selections.md`).
- Domain numbering after a `Difference` is not intuitive: in the two-domain `EcTCylinderStationary` model the shell is domain 1 and the core is domain 2, so the cases bind materials to published selections instead of guessing.
- When entity numbers are unavoidable, identify the domain by a measured property rather than by order: rank the domains by a sampled radius and assign the inner and outer shell from that.
- Print each material's resolved set with `material(...).selection().entities()` and check the count and domain IDs before solving.
- The union of the material selections must cover every domain exactly once; with entity numbers, compare the union against `geom("geom1").getNDomains()` rather than trusting that no domain was skipped or claimed twice.

Evidence: `examples/analytic/EcTCylinderStationary.java`, `examples/physical/EcTSmBusbarStationary.java`; COMSOL 6.2.

## Nonlinear property expressions

A material property may be a single expression that references the dependent variable, which makes the material law field-dependent.

```java
model.param().set("k0", "50[W/(m*K)]", "conductivity at Tref");
model.param().set("beta", "0.004[1/K]", "temperature coefficient");
model.param().set("Tref", "293[K]", "reference temperature");

model.component(comp).material().create("mat1", "Common");
model.component(comp).material("mat1").propertyGroup("def")
        .set("thermalconductivity", "k0*(1+beta*(T-Tref))");
```

- The value is one expression string, not a `String[][]`; the dependent variable `T` is legal inside it and COMSOL re-evaluates the property during the nonlinear iteration.
- No extra study or solver setting was needed: a plain `Stationary` step on the default sequence converged with the temperature-dependent conductivity.
- Validate against a reference that handles the nonlinearity. For `k(T) = k0(1 + beta(T - Tref))` the steady equation is linearized by the transform `phi = T + beta*T^2/2 - beta*Tref*T`, so `phi` is linear across the slab and `T` follows in closed form; the constant-conductivity profile is not the reference.

Evidence: `examples/analytic/TmSlabNonlinear.java` (k(T) slab with the variable-transform solution), COMSOL 6.2.
