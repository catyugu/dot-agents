import com.comsol.model.Model;
import com.comsol.model.SelectionFeature;
import com.comsol.model.util.ModelUtil;
import java.util.Arrays;

/**
 * Eigenfrequencies of a 3D cantilever beam: the degenerate first bending pair.
 *
 * <p>Solid mechanics (solid) on a 1.5 m beam with a 0.1 m square cross section, fixed at x = 0.
 * A square section makes the two first bending modes degenerate, so both lowest eigenfrequencies
 * must sit at the Euler-Bernoulli value f1 = (1.8751)^2 sqrt(E I / (rho A L^4)) / (2 pi) = 36.2 Hz,
 * with the next pair near 226.7 Hz. The exported modal displacements identify each mode's bending
 * axis, so the verification can check the pair is orthogonal rather than ordered.
 *
 * <p>The fixed face is a named Box selection (a thin band around x = 0 with condition "inside"), so
 * the constraint follows the geometry. Beam length, cross-section, stiffness and density are model
 * parameters.
 *
 * <p>Arguments: args[0] = MPH path, args[1] = frequency CSV, args[2] = modal displacement CSV.
 */
public class SmCantileverEigenfrequency {
    public static void main(String[] args) throws Exception {
        Model model = ModelUtil.create("Model");
        String comp = "comp1";

        model.param().set("L_b", "1.5[m]", "beam length");
        model.param().set("b_b", "0.1[m]", "square cross-section side");
        model.param().set("E_b", "200[GPa]", "Young's modulus");
        model.param().set("nu_b", "0.3", "Poisson ratio");
        model.param().set("rho_b", "7850[kg/m^3]", "density");

        model.component().create(comp, true);
        model.component(comp).geom().create("geom1", 3);
        model.component(comp).geom("geom1").create("blk1", "Block");
        model.component(comp).geom("geom1").feature("blk1")
                .set("size", new String[] {"L_b", "b_b", "b_b"});
        model.component(comp).geom("geom1").feature("blk1")
                .set("pos", new String[] {"0", "-b_b/2", "-b_b/2"});
        model.component(comp).geom("geom1").run();

        SelectionFeature fixed = model.component(comp).selection().create("fixed", "Box");
        fixed.set("entitydim", "2");
        fixed.set("xmin", "-1e-6[m]");
        fixed.set("xmax", "1e-6[m]");
        fixed.set("ymin", "-b_b");
        fixed.set("ymax", "b_b");
        fixed.set("zmin", "-b_b");
        fixed.set("zmax", "b_b");
        fixed.set("condition", "inside");
        System.out.println("FIXED_FACES=" + Arrays.toString(fixed.entities()));

        model.component(comp).material().create("mat1", "Common");
        model.component(comp).material("mat1").propertyGroup("def")
                .set("density", new String[][] {{"rho_b"}});
        model.component(comp).physics().create("solid", "SolidMechanics", "geom1");
        model.component(comp).physics("solid").feature("lemm1").set("E_mat", "userdef");
        model.component(comp).physics("solid").feature("lemm1").set("E", "E_b");
        model.component(comp).physics("solid").feature("lemm1").set("nu_mat", "userdef");
        model.component(comp).physics("solid").feature("lemm1").set("nu", "nu_b");

        model.component(comp).physics("solid").create("fix1", "Fixed", 2);
        model.component(comp).physics("solid").feature("fix1").selection().named("fixed");

        // Mesh: explicit Size control (hmax about b/3 keeps the bending modes from softening).
        model.component(comp).mesh().create("mesh1");
        com.comsol.model.MeshFeature ftet = model.component(comp).mesh("mesh1").create("ftet1", "FreeTet");
        com.comsol.model.MeshFeature gsize = ftet.create("size1", "Size");
        gsize.set("custom", "on");
        gsize.set("hmax", "0.035[m]");
        gsize.set("hmin", "0.01[m]");
        gsize.set("hgrad", 1.5);
        model.component(comp).mesh("mesh1").run();

        model.study().create("std1");
        model.study("std1").create("eig", "Eigenfrequency");
        model.study("std1").feature("eig").set("neigsactive", "on");
        model.study("std1").feature("eig").set("neigs", "4");
        model.study("std1").run();
        System.out.println("SMCANTEIG_SOLVE_OK");

        // Frequencies: a Global plot group, one line per mode, exported as CSV.
        model.result().create("pg1", "PlotGroup1D");
        model.result("pg1").set("data", "dset1");
        model.result("pg1").create("glob1", "Global");
        model.result("pg1").feature("glob1").set("expr", new String[] {"freq"});
        model.result("pg1").run();
        String csvOut = args.length > 1 ? args[1] : "SmCantileverEigenfrequency.csv";
        model.result().export().create("data1", "Plot");
        model.result().export("data1").set("plotgroup", "pg1");
        model.result().export("data1").set("filename", csvOut);
        model.result().export("data1").run();

        // Modal displacements for shape identification (one column triple per mode). Solid mechanics
        // displacement variables carry no "solid." prefix (verified on SmCylinder).
        model.result().export().create("data2", "Data");
        model.result().export("data2").set("data", "dset1");
        String dispOut = args.length > 2 ? args[2] : "modes.csv";
        model.result().export("data2").set("filename", dispOut);
        model.result().export("data2").set("expr", new String[] {"u", "v", "w"});
        model.result().export("data2").run();

        String outPath = args.length > 0 ? args[0] : "SmCantileverEigenfrequency.mph";
        model.save(outPath);
        System.out.println("SMCANTEIG_OK");
    }
}
