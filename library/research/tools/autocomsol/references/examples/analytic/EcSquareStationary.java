import com.comsol.model.Model;
import com.comsol.model.SelectionFeature;
import com.comsol.model.util.ModelUtil;
import java.util.Arrays;

/**
 * Steady conduction through a 2D square plate: the smallest complete model in this library.
 *
 * <p>Currents (ConductiveMedia) on a 1 m square centred at the origin. The left edge carries a
 * voltage terminal at V0, the right edge is grounded, and the field is the linear profile
 * V = V0 * (0.5 - x / L): the exported current density must be sigma * V0 / L everywhere.
 *
 * <p>Both edges are native box selections bound through {@code selection().named(...)}, and every
 * dimension is a COMSOL parameter, so the saved model can be re-parameterized and rebuilt in
 * COMSOL Desktop.
 */
public class EcSquareStationary {
    public static void main(String[] args) throws Exception {
        Model model = ModelUtil.create("Model");
        String comp = "comp1";

        model.param().set("L", "1[m]", "plate side");
        model.param().set("sigma", "5.998e7[S/m]", "electric conductivity");
        model.param().set("V0", "1[V]", "applied voltage");

        model.component().create(comp, true);
        model.component(comp).geom().create("geom1", 2);
        model.component(comp).geom("geom1").create("sq1", "Square");
        model.component(comp).geom("geom1").feature("sq1").set("size", "L");
        model.component(comp).geom("geom1").feature("sq1").set("pos", new String[] {"-L/2", "-L/2"});
        model.component(comp).geom("geom1").run();

        SelectionFeature left = edgeAtX(model, comp, "left", "-L/2");
        SelectionFeature right = edgeAtX(model, comp, "right", "L/2");
        System.out.println("LEFT_EDGES " + Arrays.toString(left.entities()));
        System.out.println("RIGHT_EDGES " + Arrays.toString(right.entities()));

        model.component(comp).material().create("mat1", "Common");
        model.component(comp).material("mat1").propertyGroup("def")
                .set("electricconductivity", new String[][] {{"sigma"}});

        model.component(comp).physics().create("ec", "ConductiveMedia", "geom1");
        model.component(comp).physics("ec").create("term1", "Terminal", 1);
        model.component(comp).physics("ec").feature("term1").selection().named("left");
        model.component(comp).physics("ec").feature("term1").set("TerminalType", "Voltage");
        model.component(comp).physics("ec").feature("term1").set("V0", "V0");

        model.component(comp).physics("ec").create("gnd1", "Ground", 1);
        model.component(comp).physics("ec").feature("gnd1").selection().named("right");

        model.component(comp).mesh().create("mesh1");
        model.component(comp).mesh("mesh1").autoMeshSize(2);
        model.component(comp).mesh("mesh1").run();

        model.study().create("std1");
        model.study("std1").create("stat", "Stationary");
        model.study("std1").run();

        String csvOut = args.length > 1 ? args[1] : "EcSquareStationary.csv";
        model.result().export().create("data1", "Data");
        model.result().export("data1").set("data", "dset1");
        model.result().export("data1").set("filename", csvOut);
        model.result().export("data1").set("expr", new String[] {"V", "ec.normJ"});
        model.result().export("data1").run();

        model.save(args.length > 0 ? args[0] : "EcSquareStationary.mph");
        System.out.println("EC_SQUARE_OK");
    }

    /** Selects the vertical edge lying at x by a thin box with full containment. */
    private static SelectionFeature edgeAtX(Model model, String comp, String tag, String x) {
        SelectionFeature sel = model.component(comp).selection().create(tag, "Box");
        sel.set("entitydim", "1");
        sel.set("xmin", "(" + x + ")-1e-6[m]");
        sel.set("xmax", "(" + x + ")+1e-6[m]");
        sel.set("ymin", "-2*L");
        sel.set("ymax", "2*L");
        sel.set("condition", "inside");
        return sel;
    }
}
