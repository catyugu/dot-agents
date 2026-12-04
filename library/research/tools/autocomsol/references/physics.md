# Physics interfaces and features

This file covers registered COMSOL 6.2 interface names, their domain feature tags, boundary and load features, and the variable names a Java model may rely on.

## Interface registry

Each interface string is a registered runtime key; the domain feature tag is the node that carries the material properties and the primary field.

| Interface string       | Domain feature tag (op class)                 | Material property keys                                                | Primary variable     |
| ---------------------- | --------------------------------------------- | --------------------------------------------------------------------- | -------------------- |
| `ConductiveMedia`      | `cucn1` (`CurrentConservation`)               | `electricconductivity`, `relpermittivity`                             | `V`                  |
| `Electrostatics`       | `ccn1` (`ChargeConservation`)                 | `epsilonr`                                                            | `V`                  |
| `HeatTransfer`         | `solid1` (`SolidHeatTransferModel`)           | `thermalconductivity`, `density`, `heatcapacity`                      | `T`                  |
| `SolidMechanics`       | `lemm1` (`LinearElasticMaterial`)             | `E`, `nu` set on `lemm1` (`E_mat`/`nu_mat` = `userdef` or `from_mat`) | `u`, `v`, `w`        |
| `ElectromagneticWaves` | `wee1` (`WaveEquationElectric`, auto-created) | material model `RefractiveIndex`, property `n`                        | `emw.S11`, `emw.S21` |

```java
model.component("comp1").physics().create("ec", "ConductiveMedia", "geom1");
model.component("comp1").physics().create("es", "Electrostatics", "geom1");
model.component("comp1").physics().create("ht", "HeatTransfer", "geom1");
model.component("comp1").physics().create("solid", "SolidMechanics", "geom1");
model.component("comp1").physics().create("emw", "ElectromagneticWaves", "geom1");
model.component("comp1").physics("solid").feature("lemm1").set("E_mat", "userdef");
model.component("comp1").physics("solid").feature("lemm1").set("E", "E_b");
```

- The fixed domain tags are `cucn1`, `ccn1`, `solid1`, `lemm1`, `wee1`; material properties are written through `material(tag).propertyGroup("def").set(...)`, except the elastic pair that `lemm1` takes itself when `E_mat`/`nu_mat` are `userdef`.
- `ConductiveMedia` (electric currents) needs `relpermittivity` as well as `electricconductivity` for `CurrentConservation`.
- `HeatTransfer` is the pure solid heat transfer interface; `HeatTransferInSolids` is not registered.
- `ElectromagneticWaves` sets `DisplacementFieldModel=RefractiveIndex` on `wee1`, so the material `n` drives the wave equation.
- `SolidMechanics` accepts `prop("AddMixedFormPressure").set("AddMixedFormPressure", "1")` but adds no pressure field and no `order_pressure` key — there is no u/p mixed-discretization API on 6.2.

The names below fail at `create` time; the right-hand column is what the reference cases use instead.

| String                                                                         | Status                                       | Use instead                                              |
| ------------------------------------------------------------------------------ | -------------------------------------------- | -------------------------------------------------------- |
| `ElectricCurrents`                                                             | not registered                               | `ConductiveMedia`                                        |
| `HeatTransferInSolids`                                                         | not registered ("Unknown physics interface") | `HeatTransfer`                                           |
| `MagneticFields`, `MagneticFieldsNoCurrents`, `MagneticAndElectricFields`      | not registered                               | `MagneticFieldsCurrentsOnly` (registered, not validated) |
| `InductionCurrents`, `MagneticFieldsCurrentsOnly`, `ElectricInductionCurrents` | registered, no bundled case                  | —                                                        |
| `FixedConstraint`, `PrescribedDisplacement`                                    | not registered                               | `Fixed`, `Roller`                                        |
| `Temperature`, `HeatFlux`                                                      | not registered                               | `TemperatureBoundary`, `HeatFluxBoundary`                |

- Every replacement above is exercised by a bundled case; the unregistered names were rejected on the same 6.2 installation. For a string that is in no reference, probe it first (api-evidence.md) — that is the only authority for a new name.

Evidence: registration probes on the ACDC and SolidMechanics registries; cases EcSquareStationary (ConductiveMedia), EcTCylinderStationary (HeatTransfer, SolidMechanics), EcTSmCubeTransient (HeatTransfer, SolidMechanics), EmwSlabSweepFrequency (ElectromagneticWaves); `Electrostatics` is registration-only, no bundled case; COMSOL 6.2.

## Electric boundary features: terminal and ground

`Terminal` and `Ground` are boundary features of the ACDC interfaces; a voltage terminal needs `TerminalType` written explicitly because the default is the charge type.

```java
model.component("comp1").physics("ec").create("term1", "Terminal", 2);
model.component("comp1").physics("ec").feature("term1").selection().named("top");
model.component("comp1").physics("ec").feature("term1").set("TerminalType", "Voltage");
model.component("comp1").physics("ec").feature("term1").set("V0", "V0");
model.component("comp1").physics("ec").create("gnd1", "Ground", 2);
model.component("comp1").physics("ec").feature("gnd1").selection().named("bottom");
```

- The dimension argument is `2` for a face feature of a 3D component and `1` for an edge feature of a 2D component.
- `TerminalType` defaults to the charge type; omitting it leaves a trivial potential field, and the solve stays clean with no warning.
- `V0` is an expression string — a parameter name or a number with units.

Evidence: EcSquareStationary, EcTCylinderStationary, EcTSmCubeTransient, EcTSmBusbarStationary, COMSOL 6.2.

## Thermal boundary features: temperature and heat flux

`TemperatureBoundary` imposes a temperature, `HeatFluxBoundary` imposes a flux and becomes a convective (Robin) condition when `HeatFluxType` is set.

```java
model.component("comp1").physics("ht").feature("init1").set("T", "Tinf");
model.component("comp1").physics("ht").create("temp_bot", "TemperatureBoundary", 2);
model.component("comp1").physics("ht").feature("temp_bot").selection().set(z0);
model.component("comp1").physics("ht").feature("temp_bot").set("T0", "T0");
model.component("comp1").physics("ht").create("hf_conv", "HeatFluxBoundary", 2);
model.component("comp1").physics("ht").feature("hf_conv").selection().set(conv);
model.component("comp1").physics("ht").feature("hf_conv").set("HeatFluxType", "ConvectiveHeatFlux");
model.component("comp1").physics("ht").feature("hf_conv").set("Text", "Tinf");
model.component("comp1").physics("ht").feature("hf_conv").set("h", "h_conv");
```

- Feature strings are `TemperatureBoundary` and `HeatFluxBoundary`; `Temperature` and `HeatFlux` are not registered, and a boundary with no heat feature stays insulated (the end caps of the cylinder case keep the default `ins1`).
- The heat boundary pair is default-heavy: `T0`, `HeatFluxType`, `h` and `Text` all carry a value the model has to override — the property table at the end of this file lists the defaults.
- Do not name a convection-coefficient parameter `h`: it is a COMSOL built-in and the solve fails with "Duplicate parameter/variable name"; `h_conv` is the validated name.

Evidence: EcTSmCubeTransient (3D convective faces), TRingTransient (2D, dimension 1), EcTCylinderStationary; COMSOL 6.2.

## Structural constraints and loads

`Fixed`, `Roller`, `BoundaryLoad` and `RigidMotionSuppression` cover what the reference cases need; `FixedConstraint` and `PrescribedDisplacement` do not exist.

```java
model.component("comp1").physics("solid").create("fix1", "Fixed", 2);
model.component("comp1").physics("solid").feature("fix1").selection().named("fixed");
model.component("comp1").physics("solid").create("sym_x", "Roller", 2);
model.component("comp1").physics("solid").feature("sym_x").selection().set(faceX0);
model.component("comp1").physics("solid").create("bl1", "BoundaryLoad", 2);
model.component("comp1").physics("solid").feature("bl1").selection().set(faceXW);
model.component("comp1").physics("solid").feature("bl1").set("LoadType", "ForceArea");
model.component("comp1").physics("solid").feature("bl1").set("FperArea", new String[] {"1e6", "0", "0"});
```

- `LoadType` accepts `ForceArea`, `TotalForce`, `FollowerPressure`, `Resultant`; `FperArea` is a three-component string array and may reference coordinates (`"M_b*y/I_b"` gives a linear bending stress).
- `Roller` constrains the normal displacement of the selected boundary, which is the symmetry constraint of a quarter model; `RigidMotionSuppression` is a domain feature (dimension `3`) to add when symmetry constraints alone leave a rigid mode, and its `contributingPoints` defaults to `automatic`.

Evidence: SmPlateHoleStationary (Roller, BoundaryLoad, RigidMotionSuppression), SmCantileverEigenfrequency (Fixed), EcTSmCubeTransient (Roller pair); COMSOL 6.2.

## Convective flux ambient: `Text`, not `minput_temperature`

A convective `HeatFluxBoundary` takes its ambient temperature from `Text`; `minput_temperature` is legal, listed, accepted — and inert.

```java
// contract layer: both keys exist, both accept a write
System.out.println(java.util.Arrays.toString(
        model.component("comp1").physics("ht").feature("hf1").properties()));
// behavior layer: only Text changes the solution
model.component("comp1").physics("ht").feature("hf1").set("minput_temperature", "393.15[K]");
model.component("comp1").physics("ht").feature("hf1").set("Text", "293.15[K]");
```

- `hasProperty`, `properties()` and `set()` all accept `minput_temperature`, and its source accepts `root.<comp>.<field>`, `userdef` and `fromCommonDef`; nothing about the write looks wrong, yet setting it alone leaves the ambient at the `293.15[K]` default — a clean solve, no warning, and a wrong convective flux.
- `Text_src` accepts only `userdef`, so `Text` is always a user expression.
- GUI-serialized models carry both keys with `minput_temperature` left at `293.15[K]` while `Text` holds the physical ambient — read `Text` when mining a model for its ambient temperature.

Evidence: 3D conduction block probe with a convective end face at hL/k = 1 and an analytic end temperature (`ProbeSuite` `thermal.native_results`), COMSOL 6.2, 2026-12-04.

## Wave ports and Floquet periodic conditions

`Port` and `PeriodicCondition` are emw boundary features; a plane-wave unit cell needs a periodic port on each face normal to the propagation and a Floquet condition on each periodic face pair.

```java
model.component("comp1").physics("emw").feature("wee1").set("DisplacementFieldModel", "RefractiveIndex");
model.component("comp1").physics("emw").create("port1", "Port", 2);
model.component("comp1").physics("emw").feature("port1").selection().named("port_bottom");
model.component("comp1").physics("emw").feature("port1").set("PortName", "1");
model.component("comp1").physics("emw").feature("port1").set("PortType", "Periodic");
model.component("comp1").physics("emw").feature("port1").set("Eampl", new String[][] {{"0"}, {"1"}, {"0"}});
model.component("comp1").physics("emw").create("pc1", "PeriodicCondition", 2);
model.component("comp1").physics("emw").feature("pc1").selection().named("x_pair");
model.component("comp1").physics("emw").feature("pc1").set("PeriodicType", "Floquet");
model.component("comp1").physics("emw").feature("pc1").set("Floquet_source", "FromPeriodicPort");
```

- A periodic port also takes `n` (9-component refractive index), `alpha1_inc` (incidence angle), `Pin`, and `PortExcitation` (`on` for the excited port, `off` for the receiving one); `SlitType`, `PortOrientation` and `InputType` already default to `PECBacked`, `ForwardPort` and `E` and still read back that way after `PortType=Periodic`, so re-read them whenever you change an enum key.
- The Floquet pair must be mesh-identical: an `IdenticalMesh` with `selection("group1")`/`selection("group2")` on the same two face selections, or the periodic pairing and the mesh pairing drift apart.
- S-parameters are exported as `emw.S11`/`emw.S21` or the dB forms `emw.S11dB`/`emw.S21dB`.

Evidence: EmwSlabSweepFrequency, COMSOL 6.2.

## Validated variable names

These expressions resolve as written in the reference cases; export the components you assert on.

| Variable                                       | Meaning                                  | Validated on                                 |
| ---------------------------------------------- | ---------------------------------------- | -------------------------------------------- |
| `V`                                            | electric potential                       | EcSquareStationary, EcTCylinderStationary    |
| `ec.normJ`                                     | current density magnitude                | EcSquareStationary                           |
| `ec.Qrh`                                       | resistive (Joule) heat source            | EcTSmBusbarStationary                        |
| `es.normE`                                     | electric field magnitude                 | tag map only, no bundled case                |
| `T`                                            | temperature                              | EcTSmCubeTransient, EcTCylinderStationary    |
| `u`, `v`, `w`                                  | displacement components, no prefix       | SmCantileverEigenfrequency                   |
| `solid.mises`, `solid.disp`                    | von Mises stress, displacement magnitude | SmPlateHoleStationary, EcTSmBusbarStationary |
| `solid.sx`, `solid.sy`, `solid.sz`             | stress components, 3D                    | EcTSmCubeTransient, SmPlateHoleStationary    |
| `solid.SX`, `solid.SY`, `solid.SXY`            | stress components, 2D plane stress       | measured on 6.2, 2026-12-04                  |
| `emw.S11`, `emw.S21`, `emw.S11dB`, `emw.S21dB` | S-parameters, linear and dB              | EmwSlabSweepFrequency                        |

```java
model.result().export().create("data1", "Data");
model.result().export("data1").set("data", "dset1");
model.result().export("data1").set("filename", csvOut);
model.result().export("data1").set("expr", new String[] {"T", "u", "v", "w", "solid.mises"});
model.result().export("data1").run();
```

- Displacement variables carry no `solid.` prefix; `solid.u` fails with "Undefined variable".
- Stress components follow the component case of the interface: 3D exports `solid.sx/sy/sz`, 2D plane stress exports `solid.SX/SY/SXY`. `solid.mises` and `solid.disp` exist in both.
- Export the stress components, not only the magnitude: the magnitude mixes in Poisson contraction and cannot check an axial profile. The export mechanics are in results.md.
- `solid.RFx`, `solid.RFy` and `solid.RFz` are reaction-force components, but a `Fixed` constraint is enforced by elimination: `intop_end(solid.RFx)` returned 0 on both fixed faces of the fuse probe. A reaction there has to come from `intop(solid.sx)` over the constrained face. An official `.mph` uses `-2*intop1(solid.RFx)` where the reaction is not eliminated; treat the variable as available but zero on a `Fixed` face.

Evidence: cases named in the table; fuse probe (`solid.RFx` zero on `Fixed`, `intop(solid.sx)` reaction); COMSOL 6.2, 2026-12-04.

## Element order on a physics interface

See `mesh-discretization.md`: `prop("ShapeProperty")` sets the per-field discretization order, the
legal codes depend on the interface family, and `component().sorder(...)` is a different knob
(geometry shape order, which is what an exported mesh carries).

## Properties that are inert or default-heavy

Read `getString(key)` on a freshly created feature to get the interface default; a `set` that writes that value changes nothing. The read-back method is in `api-evidence.md`; the table below is the per-feature result.

| Property                                                 | Default on 6.2          | Action                                                                     |
| -------------------------------------------------------- | ----------------------- | -------------------------------------------------------------------------- |
| `Terminal.TerminalType`                                  | charge terminal         | write `Voltage`                                                            |
| `TemperatureBoundary.T0`                                 | `293.15[K]`             | write the boundary temperature; `T0_src` is already `userdef`              |
| `HeatFluxBoundary.HeatFluxType`                          | `GeneralInwardHeatFlux` | write `ConvectiveHeatFlux`                                                 |
| `HeatFluxBoundary.h`                                     | `0`                     | write the coefficient (`HeatTransferCoefficientType` is already `UserDef`) |
| `HeatFluxBoundary.Text`                                  | `293.15[K]`             | write the ambient                                                          |
| `HeatFluxBoundary.minput_temperature`                    | `293.15[K]`             | inert for the flux                                                         |
| `ThermalExpansion.alpha_mat`                             | `from_mat`              | omit unless overriding the material                                        |
| `ThermalExpansion.minput_strainreferencetemperature_src` | `fromCommonDef`         | write `userdef`                                                            |
| `Eigenfrequency.neigsactive`                             | —                       | write `on`; values are `on`/`off`                                          |

- Removing a `set` that writes a default is a behavior-layer change to prove, not a refactor to reason about: re-run the analytic check at the same tolerance afterwards — a default read alone cannot separate an inert key from an effective one.

Evidence: default-read probes on HeatFluxBoundary, TemperatureBoundary, ThermalExpansion and emw Port, plus the analytic cases for each removal; COMSOL 6.2.
