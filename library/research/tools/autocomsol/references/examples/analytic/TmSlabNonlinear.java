import com.comsol.model.Model;
import com.comsol.model.SelectionFeature;
import com.comsol.model.util.ModelUtil;
import java.util.Arrays;

/**
 * Steady conduction through a 3D slab with temperature-dependent conductivity.
 *
 * <p>Heat transfer (ht) in a 0.2 m cube: the x = -L/2 face is held at T1 = 600 K, the x = +L/2
 * face at T2 = 300 K, the other four faces are insulated, and the conductivity is
 * k(T) = k0 (1 + beta (T - Tref)) with beta = 0.004 1/K.
 *
 * <p>With phi = T + beta T^2 / 2 - beta Tref T the steady equation becomes d2phi/dx2 = 0, so phi is
 * linear across the slab and T follows in closed form. At this beta the mid-plane temperature
 * (476.8 K) sits 26.8 K above the linear-conduction value, which is what the verification separates.
 *
 * <p>Both faces are named Box selections: a thin band around each plane with condition "inside"
 * keeps out the four side faces that only touch the plane along an edge.
 *
 * <p>Arguments: args[0] = MPH path, args[1] = CSV path. Requires the Heat Transfer module.
 */
public class TmSlabNonlinear {
    public static void main(String[] args) throws Exception {
        Model model = ModelUtil.create("Model");
        String comp = "comp1";

        model.param().set("L", "0.2[m]", "slab edge length");
        model.param().set("T1", "600[K]", "hot face temperature at x = -L/2");
        model.param().set("T2", "300[K]", "cold face temperature at x = +L/2");
        model.param().set("Tref", "293[K]", "reference temperature of k(T)");
        model.param().set("k0", "50[W/(m*K)]", "conductivity at Tref");
        model.param().set("beta", "0.004[1/K]", "conductivity temperature coefficient");

        model.component().create(comp, true);
        model.component(comp).geom().create("geom1", 3);
        model.component(comp).geom("geom1").create("blk1", "Block");
        model.component(comp).geom("geom1").feature("blk1").set("size", new String[] {"L", "L", "L"});
        model.component(comp).geom("geom1").feature("blk1")
                .set("pos", new String[] {"-L/2", "-L/2", "-L/2"});
        model.component(comp).geom("geom1").run();

        SelectionFeature xMinus = faceAtX(model, comp, "x_minus", "-L/2");
        SelectionFeature xPlus = faceAtX(model, comp, "x_plus", "L/2");
        System.out.println("X_MINUS=" + Arrays.toString(xMinus.entities()));
        System.out.println("X_PLUS=" + Arrays.toString(xPlus.entities()));

        model.component(comp).material().create("mat1", "Common");
        model.component(comp).material("mat1").propertyGroup("def")
                .set("thermalconductivity", "k0*(1+beta*(T-Tref))");

        model.component(comp).physics().create("ht", "HeatTransfer", "geom1");

        model.component(comp).physics("ht").create("temp1", "TemperatureBoundary", 2);
        model.component(comp).physics("ht").feature("temp1").selection().named("x_minus");
        model.component(comp).physics("ht").feature("temp1").set("T0", "T1");

        model.component(comp).physics("ht").create("temp2", "TemperatureBoundary", 2);
        model.component(comp).physics("ht").feature("temp2").selection().named("x_plus");
        model.component(comp).physics("ht").feature("temp2").set("T0", "T2");

        model.component(comp).mesh().create("mesh1");
        model.component(comp).mesh("mesh1").autoMeshSize(3);
        model.component(comp).mesh("mesh1").run();

        model.study().create("std1");
        model.study("std1").create("stat", "Stationary");
        model.study("std1").run();

        String csvOut = args.length > 1 ? args[1] : "TmSlabNonlinear.csv";
        model.result().export().create("data1", "Data");
        model.result().export("data1").set("data", "dset1");
        model.result().export("data1").set("filename", csvOut);
        model.result().export("data1").set("expr", new String[] {"T"});
        model.result().export("data1").run();

        String outPath = args.length > 0 ? args[0] : "TmSlabNonlinear.mph";
        model.save(outPath);

        System.out.println("TmSlabNonlinear_OK");
        System.out.println("TAG_ht=" + (model.component(comp).physics("ht") != null));
    }

    /** Selects the face lying in the plane x by a thin box that contains it completely. */
    private static SelectionFeature faceAtX(Model model, String comp, String tag, String x) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Box");
        sel.set("entitydim", "2");
        sel.set("xmin", "(" + x + ")-1e-6[m]");
        sel.set("xmax", "(" + x + ")+1e-6[m]");
        sel.set("ymin", "-2*L");
        sel.set("ymax", "2*L");
        sel.set("zmin", "-2*L");
        sel.set("zmax", "2*L");
        sel.set("condition", "inside");
        return sel;
    }
}
