import com.comsol.model.Model;
import com.comsol.model.SelectionFeature;
import com.comsol.model.util.ModelUtil;
import java.util.Arrays;

/**
 * Transient conduction in a 2D steel annulus: Dirichlet inner wall, convective outer wall.
 *
 * <p>Heat transfer (ht) on an annulus r_in = 0.2 m, r_out = 0.5 m. The inner circle is held at
 * T1 = 473 K, the outer circle exchanges heat with Tinf = 293 K through h_conv = 100 W/(m^2*K),
 * and the annulus starts at Tinf. The exported field is checked against the Carslaw-Jaeger
 * solution: the radial steady state T_s(r) = T1 + A ln(r/r_in) with
 * A = -(h r_out / k)(T1 - Tinf) / (1 + (h r_out / k) ln(r_out/r_in)), plus the Bessel series for
 * the transient part.
 *
 * <p>Both walls are named selections: the inner circle is a Ball enclosing everything within r_in,
 * the outer wall is its Complement. The boundary conditions therefore follow the geometry instead
 * of edge numbers.
 *
 * <p>Arguments: args[0] = MPH path, args[1] = CSV path. Requires the Heat Transfer module.
 */
public class TRingTransient {
    public static void main(String[] args) throws Exception {
        Model model = ModelUtil.create("Model");
        String comp = "comp1";

        model.param().set("r_in", "0.2[m]", "inner radius");
        model.param().set("r_out", "0.5[m]", "outer radius");
        model.param().set("T1", "473[K]", "inner wall temperature");
        model.param().set("Tinf", "293[K]", "ambient temperature");
        model.param().set("h_conv", "100[W/(m^2*K)]", "convective heat transfer coefficient");
        model.param().set("k", "50[W/(m*K)]", "thermal conductivity");
        model.param().set("rho_val", "7850[kg/m^3]", "density");
        model.param().set("Cp_val", "500[J/(kg*K)]", "heat capacity");
        model.param().set("tmax", "3000[s]", "end time");

        model.component().create(comp, true);
        model.component(comp).geom().create("geom1", 2);
        model.component(comp).geom("geom1").create("c_out", "Circle");
        model.component(comp).geom("geom1").feature("c_out").set("r", "r_out");
        model.component(comp).geom("geom1").feature("c_out").set("pos", new String[] {"0", "0"});
        model.component(comp).geom("geom1").create("c_in", "Circle");
        model.component(comp).geom("geom1").feature("c_in").set("r", "r_in");
        model.component(comp).geom("geom1").feature("c_in").set("pos", new String[] {"0", "0"});
        model.component(comp).geom("geom1").create("diff1", "Difference");
        model.component(comp).geom("geom1").feature("diff1").selection("input").set(new String[] {"c_out"});
        model.component(comp).geom("geom1").feature("diff1").selection("input2").set(new String[] {"c_in"});
        model.component(comp).geom("geom1").run();

        // The inner wall is the boundary enclosed by a ball one millimetre wider than r_in; the outer
        // wall is the rest of the annulus boundary.
        SelectionFeature inner = model.component(comp).selection().create("inner", "Ball");
        inner.set("entitydim", "1");
        inner.set("posx", "0");
        inner.set("posy", "0");
        inner.set("posz", "0");
        inner.set("r", "r_in+1e-3[m]");
        inner.set("condition", "inside");

        SelectionFeature outer = model.component(comp).selection().create("outer", "Complement");
        outer.set("entitydim", "1");
        outer.set("input", new String[] {"inner"});

        System.out.println("INNER_EDGES=" + Arrays.toString(inner.entities()));
        System.out.println("OUTER_EDGES=" + Arrays.toString(outer.entities()));

        // Common material property names thermalconductivity/density/heatcapacity. Density and heat
        // capacity bind to rho_val/Cp_val: rho and Cp are physics variables, and a parameter carrying
        // one of those names resolves to zero.
        model.component(comp).material().create("mat1", "Common");
        model.component(comp).material("mat1").propertyGroup("def")
                .set("thermalconductivity", new String[][] {{"k"}});
        model.component(comp).material("mat1").propertyGroup("def")
                .set("density", new String[][] {{"rho_val"}});
        model.component(comp).material("mat1").propertyGroup("def")
                .set("heatcapacity", new String[][] {{"Cp_val"}});

        model.component(comp).physics().create("ht", "HeatTransfer", "geom1");
        model.component(comp).physics("ht").feature("init1").set("T", "Tinf");

        model.component(comp).physics("ht").create("temp_in", "TemperatureBoundary", 1);
        model.component(comp).physics("ht").feature("temp_in").selection().named("inner");
        model.component(comp).physics("ht").feature("temp_in").set("T0", "T1");

        model.component(comp).physics("ht").create("hf_out", "HeatFluxBoundary", 1);
        model.component(comp).physics("ht").feature("hf_out").selection().named("outer");
        model.component(comp).physics("ht").feature("hf_out").set("HeatFluxType", "ConvectiveHeatFlux");
        model.component(comp).physics("ht").feature("hf_out").set("Text", "Tinf");
        model.component(comp).physics("ht").feature("hf_out").set("h", "h_conv");

        model.component(comp).mesh().create("mesh1");
        model.component(comp).mesh("mesh1").autoMeshSize(2);
        model.component(comp).mesh("mesh1").run();

        model.study().create("std1");
        model.study("std1").create("time", "Transient");
        model.study("std1").feature("time").set("tlist",
                "range(0,100[s],500[s]) range(1500,1500,tmax)");
        model.study("std1").run();

        String csvOut = args.length > 1 ? args[1] : "TRingTransient.csv";
        model.result().export().create("data1", "Data");
        model.result().export("data1").set("data", "dset1");
        model.result().export("data1").set("filename", csvOut);
        model.result().export("data1").set("expr", new String[] {"T"});
        model.result().export("data1").run();

        String outPath = args.length > 0 ? args[0] : "TRingTransient.mph";
        model.save(outPath);

        System.out.println("T2_OK");
        System.out.println("TAG_ht=" + (model.component(comp).physics("ht") != null));
    }
}
