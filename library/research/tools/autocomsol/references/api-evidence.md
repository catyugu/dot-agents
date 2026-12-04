# API evidence before writing a case

A COMSOL API string is a runtime registry key, so it has to come from a source that knows the registry rather than from memory.

## Start with the Java COMSOL generates

The cheapest authoritative answer to "how is this called" is a Java file COMSOL itself generated from a working model.

| Route                        | What it gives                                                                                  |
| ---------------------------- | ---------------------------------------------------------------------------------------------- |
| Save as Model File for Java  | the full build sequence of the open model: geometry, selections, physics, mesh, study, exports |
| Record Code                  | every GUI operation performed while recording, as Java, in the order the GUI applies it        |
| Record Method                | the same calls wrapped as a reusable model method                                              |
| Compact History              | removes redundant history entries before an export, so the file reflects the final model state |
| Programming Reference Manual | documented method names, argument types, and call order                                        |
| Java API reference           | the interface and class signatures behind those methods                                        |

- Build a minimal model in the Desktop, save it as a Model File for Java, and read the generated sequence. It carries the property keys and the call order the GUI itself uses.
- Record Code is the shortest route for a sequence that depends on earlier state (selection before physics, mesh before study); Record Method does the same for a method body.
- Compact the history first when the model was edited heavily, or the export replays every intermediate operation.
- Generated code is a hypothesis for your own model, not a template: it writes absolute tags, GUI defaults, and redundant `set` calls. Compile and run it once, then keep only what your case needs.
- These are the vendor-documented routes. This repository validates strings headlessly, through the fallbacks below; a generated file that was never compiled here is not yet local evidence.

## Jar class listing for existence

When no Desktop session is available, list the installation jars to learn which operators exist before spending any solve time on a guessed string.

```bash
COMSOL_ROOT="D:/Program Files/COMSOL/COMSOL62/Multiphysics"
unzip -l "$COMSOL_ROOT/plugins/com.comsol.geommesh_1.0.0.jar" \
  | grep -iE 'geom/Op(Array|Mirror|Move|Rotate|Pattern|Fillet|Chamfer)'
unzip -l "$COMSOL_ROOT/plugins/com.comsol.api_1.0.0.jar" \
  | grep -iE 'ImageExport|NumericalFeature|SurfacePlot|PlotGroup'
unzip -l "$COMSOL_ROOT/plugins/com.comsol.model_1.0.0.jar" | grep -iE 'StudyStep'
```

- `com.comsol.geommesh` holds the `Op*` geometry operators, `com.comsol.api` the interfaces, exports, and derived values, `com.comsol.model` the study-step implementations.
- The listing shows `OpArray` and no `OpPattern`, which is why the geometry string is `Array` and not `Pattern`.
- A class proves an operator exists, not that the `op="..."` string you plan to write is the registered one.
- The listing is the cheapest headless step and is never sufficient on its own; follow it with the serialized-model step below.

Evidence: `com.comsol.geommesh_1.0.0.jar` listing and `forced_air_cooling_with_heat_sink.mph` mining (2026-08-16); COMSOL 6.2.

## Mine an official .mph dmodel.xml for exact strings

An official model is COMSOL serializing its own registry keys, so `dmodel.xml` inside the `.mph` zip is an authoritative source for the exact string.

```python
import re, zipfile
z = zipfile.ZipFile(r"D:/Program Files/COMSOL/COMSOL62/Multiphysics/applications/"
                    r"Heat_Transfer_Module/Applications/forced_air_cooling_with_heat_sink.mph")
d = z.read("dmodel.xml").decode("utf-8", errors="replace")
print(re.findall(r'<GeomFeature op="([A-Za-z]+)"', d))       # geometry ops
print(re.findall(r'<StudyFeature op="([A-Za-z]+)"', d))     # study steps
print(re.findall(r'op="(Av[A-Za-z]+)"', d))                 # derived values
print(re.findall(r'op="(PlotGroup[A-Za-z0-9]*)"', d))       # plot groups
```

| Target             | Pattern in the file                           | Yields                              |
| ------------------ | --------------------------------------------- | ----------------------------------- |
| geometry operators | `GeomFeature` `op` attribute                  | `Array`, `Extrude`, `Union`, ...    |
| study steps        | `StudyFeature` `op` attribute                 | `Stationary`, `Eigenfrequency`, ... |
| derived values     | `op` values starting with `Av`                | `AvSurface`, `Average`, ...         |
| plot groups        | `PlotGroup` followed by an optional dimension | `PlotGroup1D/2D/3D`                 |

- Mining produces a hypothesis, not a verdict: a string present in some official model still has to be compiled and run to see whether your property names and call order are accepted.
- Precedence locally: `EmwSlabSweepFrequency` took its periodic-port strings from `applications/RF_Module/.../fresnel_equations.mph`.
- Sweeping all `applications/**/*.mph` (1839 models) gives the key-name and legal-code distribution for an interface family; defaults and rejection behaviour still need a probe.
- A GUI-serialized feature can carry several ambient or reference keys at once, and only one of them is the physical input; do not read the first key you find.

Evidence: string mining of official 6.2 application models (2026-08-16), `EmwSlabSweepFrequency`; COMSOL 6.2.

## Read discretisation-order keys from the same file

Physics order lives on a `PhysicsProp tag="ShapeProperty"` node, so the key name and its accepted codes come from the same `dmodel.xml`.

```python
# key name + a legal code, for interfaces that prefix with order_
re.findall(r'param="(order_[A-Za-z_0-9]+)" value="1\|1,\'([^\']*)\'"', d)
# interfaces without the prefix (BEM, Beam Envelopes) expose shapeorder
re.findall(r'param="(shapeorder[a-zA-Z_0-9]*)" value="1\|1,\'([^\']*)\'"', d)
```

- Locate the `<Physics op="...">` block first, then take the following `ShapeProperty`; that is what attributes a key to an interface family.
- The corpus gives legal codes only: `getAllowedPropertyValues(key)` and the error text for an illegal code come from the probe.
- The key suffix is the interface's own field name, never a component name; `order_displacement` exists, `order_u` does not.
- Two families use bare `shapeorder` instead of an `order_` prefix; the regex above keeps them separate.

Evidence: `conical_antenna.mph` mining, `physics().prop("ShapeProperty")` probes (2026-09-19); COMSOL 6.2.

## Temporary probe protocol

A throwaway class compiles against the API and prints one verdict line per unknown string, which is the only way to learn whether a call order and property name are accepted.

```java
public class ApiProbes {
    public static void main(String[] args) throws Exception {
        Model model = ModelUtil.create("Model");
        model.component().create("comp1", true);
        model.component("comp1").geom().create("geom1", 3);
        try {
            model.component("comp1").geom("geom1").create("arr1", "Array");
            System.out.println("ARRAY_OK");
        } catch (Throwable t) {
            System.out.println("ARRAY_FAIL: " + t);
        }
        // one probe block per unknown string
    }
}
```

- One probe per string, each catching `Throwable`, each printing its own `<NAME>_OK` or `<NAME>_FAIL: <exception>`.
- Compile with the bundled javac and run once through `comsolbatch`; read the verdicts from stdout, not from the exit code alone.
- Delete the scratch class once the conclusion is written into the reference; it must not enter the case list.
- A fact that will outlive the session belongs in the shared probe suite, which runs every probe in one COMSOL process; the probe's conclusion goes into the reference topic and the probe may be deleted.

Evidence: probe classes `SelectionProbe`, `NamedSelectionHeatProbe`, and the lasting `ProbeSuite`; COMSOL 6.2.

## Contract versus behaviour

`hasProperty`, `properties()`, `getAllowedPropertyValues`, and `getString` prove that a key exists and what its default is; none of them proves the solver reads it.

```java
ParameterEntity f = model.component("comp1").physics("ht").feature("hf1");
f.hasProperty("minput_temperature");          // key exists on this feature type
f.properties();                               // every legal key for the current type
f.getAllowedPropertyValues("HeatFluxType");   // legal enum values
f.getValueType("Text");                       // "String", "Double", ...
f.getString("Text");                          // current value, default if never set
```

`HeatFluxBoundary` with `HeatFluxType="ConvectiveHeatFlux"` has two ambient-temperature candidates, and the contract layer accepts both. Crossing them over two values separates them:

| Configuration | `Text`      | `minput_temperature` | Ambient that entered the flux |
| ------------- | ----------- | -------------------- | ----------------------------- |
| 1             | 273.15 K    | not written          | 273.15 K, from `Text`         |
| 2             | 373.15 K    | not written          | 373.15 K, from `Text`         |
| 3             | not written | 273.15 K             | 293.15 K, the `Text` default  |
| 4             | not written | 373.15 K             | 293.15 K, the `Text` default  |
| 5             | 273.15 K    | 373.15 K             | 273.15 K, from `Text`         |
| 6             | 373.15 K    | 273.15 K             | 373.15 K, from `Text`         |

- Every configuration that wrote only `minput_temperature` solved to the 293.15 K default ambient; `Text` decided the flux in all six.
- The behaviour test is a minimal model with an analytic answer: a 1D conduction slab with `h*L/k = 1` has a convective-face temperature of `(T_hot + T_amb)/2`, so one solved number identifies the live key.
- Set the two candidates far apart (100 K here), otherwise a mesh or tolerance effect can mimic the answer.
- `properties()` listing a key, and `set()` accepting it, are the exact conditions under which this trap is invisible.

Evidence: `HeatFluxBoundary` probe (six configurations, 2026-09-19); COMSOL 6.2.

## Default-value determination

Read a freshly created feature before writing it: `getString` returns the interface default, so a `set` of that value is noise that hides which keys matter.

```java
PhysicsFeature hf = model.component("comp1").physics("ht")
        .create("hf1", "HeatFluxBoundary", 1);
hf.getString("HeatTransferCoefficientType");   // UserDef        -> drop the set
hf.getString("HeatFluxType");                  // GeneralInwardHeatFlux -> write it
hf.getString("Text");                          // 293.15 K       -> write it
```

- Re-read after switching an enum key: a default can depend on another key's current choice, so a value read before the switch is not the value in force after it.
- The per-feature defaults and the sets worth keeping are in physics.md; this file only establishes how to read them.
- Deleting a `set` needs a behaviour run on the analytic case plus the full regression; the contract read alone cannot tell an inert property from an effective one.

Evidence: default-read probes of every feature in physics.md; COMSOL 6.2.

## Downgrade when a new string fails

A rejected string downgrades the case to an already validated equivalent instead of blocking delivery.

| Rejected                             | Fallback                                                                               | Status                            |
| ------------------------------------ | -------------------------------------------------------------------------------------- | --------------------------------- |
| geometry `Array`                     | N copied bodies plus `Union`                                                           | validated                         |
| `Image` export                       | omit the image, keep the numeric payload                                               | validated                         |
| `result().numerical()` derived value | `PlotGroup1D` plus `Global` plus a `Plot` export (the `EmwSlabSweepFrequency` pattern) | validated                         |
| `Eigenfrequency` study               | `"Eigenvalue"`, then re-verify                                                         | fallback, never triggered locally |

- Record the disproved candidate in the pitfalls list at the same time, so the next attempt does not retry it.
- Downgrade the API call, not the acceptance criterion: a fallback still has to pass the analytic or physical checks.
- Replace a string only with a locally validated one; "looks equivalent" is not evidence.

Evidence: `EmwSlabSweepFrequency`; COMSOL 6.2.

## Trigger conditions that force evidence

Collect evidence before writing the string into a case in any of these situations.

1. The string appears in no reference case and in no mapping table.
2. The string appears only in the naming table, without a `validated on <Case>` marker.
3. Cross-version or cross-module availability is in doubt, since COMSOL strings change with version and licensed module.
4. Several candidate names exist for one concept: `Array` versus `Pattern`, `Eigenfrequency` versus `Eigenvalue`, `HeatTransfer` versus `HeatTransferInSolids`.

- When two candidates are plausible, probe both and record the rejected one as a pitfall.
- The cost order is fixed: generated Java or the manual (a working call sequence, when a Desktop is available), then jar listing, then official-model mining, then a probe; skip a step only when the previous one already answered the question.
- A physics fact and an API fact are separate claims: the recipe holds the physics, this file holds how the string was established.

Evidence: `physics.md` pitfalls; COMSOL 6.2.
