# Multiphysics couplings

A coupling node binds two existing physics interfaces by tag; it is created on the component's
`multiphysics()` container, takes its selection in the interface's entity dimension, and adds one
hand-off between the two physics.

## Coupling node map

| Node type string         | Tag convention | Keys                                                                                                          | Selection                  | Effect                                         |
| ------------------------ | -------------- | ------------------------------------------------------------------------------------------------------------- | -------------------------- | ---------------------------------------------- |
| `ElectromagneticHeating` | `emh1`         | `EMHeat_physics`, `Heat_physics`                                                                              | none written by the cases  | resistive loss `ec.Qrh` into the heat equation |
| `ThermalExpansion`       | `te1`          | `Heat_physics`, `Solid_physics`, `minput_strainreferencetemperature`, `minput_strainreferencetemperature_src` | mandatory domain selection | thermal strain into `lemm1`                    |

```java
model.component("comp1").multiphysics().create("emh1", "ElectromagneticHeating");
model.component("comp1").multiphysics("emh1").set("EMHeat_physics", "ec");
model.component("comp1").multiphysics("emh1").set("Heat_physics", "ht");
```

- There is no `coupling()` call: the container is `multiphysics()`, and it takes no geometry
  argument because the node spans the component.
- The binding keys take interface tags (`"ec"`, `"ht"`, `"solid"`), not interface types, so two
  interfaces of the same type stay distinguishable.
- A model stacks one node per hand-off on the same container: `EcTSmCubeTransient` holds `emh1`
  and `te1` side by side.
- There is no study-side counterpart; the study only solves the assembled system.

## ElectromagneticHeating

Two keys: the source is an electric-currents interface, the destination a heat transfer interface.

- The node adds the resistive loss `ec.Qrh` to the heat equation, one way; a steady electro-thermal
  model then needs no manual heat source feature.
- No selection is written: the node applies on the domains both interfaces cover, so where the heat
  is generated is decided by the materials — in the coaxial case the core carries `sigma1` and the
  shell `sigma2`, and the loss stays in the core.
- Requires the ACDC and Heat Transfer modules.

## ThermalExpansion

Three keys plus the reference temperature; the domain selection is the part that fails silently
when missing.

```java
model.component("comp1").multiphysics().create("te1", "ThermalExpansion");
model.component("comp1").multiphysics("te1").selection().named("geom1_blk1_dom");
model.component("comp1").multiphysics("te1").set("Heat_physics", "ht");
model.component("comp1").multiphysics("te1").set("Solid_physics", "solid");
model.component("comp1").multiphysics("te1")
        .set("minput_strainreferencetemperature_src", "userdef");
model.component("comp1").multiphysics("te1").set("minput_strainreferencetemperature", "Tref");
```

- With no selection the node covers no domain, the thermal strain is zero, every stress vanishes,
  and the batch still exits clean — check this first when stresses are identically zero.
- `alpha_mat` defaults to `from_mat`, so the expansion coefficient comes from the material property
  `thermalexpansioncoefficient` (a 9-component vector: `alpha` on the diagonal, zeros off it).
- The reference temperature source `minput_strainreferencetemperature_src` defaults to
  `fromCommonDef`; write `userdef` together with the expression to pin it. The value may be a
  dedicated parameter (`Tref`) or the ambient temperature (`T0` in the busbar); it only has to be
  the temperature the material expansion coefficient refers to.
- The selection may be an entity list (`new int[] {1}`) or a named selection covering every domain
  (`geom1_uni1_dom` across the busbar's seven domains). Neither form takes a geometry or dimension
  argument, unlike a mesh size selection.
- The node contributes to the linear elastic material `lemm1`; a model without `SolidMechanics` has
  nothing to couple into.
- Requires the Heat Transfer and Structural Mechanics modules.

## Ordering and binding

The interfaces must exist before the node that names them; the features inside them may come later.

```java
// interfaces first
model.component("comp1").physics().create("ec", "ConductiveMedia", "geom1");
model.component("comp1").physics().create("ht", "HeatTransfer", "geom1");
model.component("comp1").physics().create("solid", "SolidMechanics", "geom1");
// then the hand-offs, in the direction the physics flows
model.component("comp1").multiphysics().create("emh1", "ElectromagneticHeating");
model.component("comp1").multiphysics("emh1").set("EMHeat_physics", "ec");
model.component("comp1").multiphysics("emh1").set("Heat_physics", "ht");
model.component("comp1").multiphysics().create("te1", "ThermalExpansion");
model.component("comp1").multiphysics("te1").set("Heat_physics", "ht");
model.component("comp1").multiphysics("te1").set("Solid_physics", "solid");
```

- Every reference case follows this order: all interfaces, then `emh1` (electric to thermal), then
  `te1` (thermal to structural).
- Physics features may be written after the node — `EcTSmBusbarStationary` sets `lemm1` properties
  and `Fixed` after `emh1` exists; only the interface itself must come first.
- Ordering is not adjacency: bind the node to the interface you want by tag, and do not rely on the
  node picking the first interface of a type.
- A thermal-structural model is the single `te1` node; the heat transfer interface is the shared
  endpoint of the chain, receiving heat from `emh1` and supplying temperature to `te1`.
- Read the binding keys back with `getString(...)` after writing them, and catch the silent cases
  (missing selection, wrong tag) with a numerical check on the coupled field, not with the exit
  code.

Evidence: `EcTCylinderStationary` (one `emh1`, two-material core/shell), `EcTSmCubeTransient`
(`emh1` plus `te1`, explicit reference temperature), `EcTSmBusbarStationary` (named selection,
seven domains, ambient as reference temperature); COMSOL 6.2.
