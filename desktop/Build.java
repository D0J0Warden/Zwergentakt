import org.teavm.backend.javascript.JSModuleType;
import org.teavm.tooling.TeaVMTool;
import org.teavm.vm.TeaVMOptimizationLevel;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

/** Übersetzt die App nach JavaScript. Aufruf: Zielordner, klein (true/false), Klassenpfade. */
public class Build {
    public static void main(String[] a) throws Exception {
        List<URL> path = new ArrayList<>();
        for (int i = 2; i < a.length; i++) path.add(new File(a[i]).toURI().toURL());
        boolean small = a[1].equals("true");
        TeaVMTool t = new TeaVMTool();
        // Eigene Klassen gehen vor, auch vor denen von TeaVM (Zeitzonen).
        t.setClassLoader(new URLClassLoader(path.toArray(new URL[0]), Build.class.getClassLoader()) {
            @Override
            public URL getResource(String name) {
                URL u = findResource(name);
                return u != null ? u : super.getResource(name);
            }

            @Override
            public java.util.Enumeration<URL> getResources(String name) throws java.io.IOException {
                List<URL> own = java.util.Collections.list(findResources(name));
                for (URL u : java.util.Collections.list(super.getResources(name))) if (!own.contains(u)) own.add(u);
                return java.util.Collections.enumeration(own);
            }
        });
        t.setTargetDirectory(new File(a[0]));
        t.setTargetFileName("app.js");
        t.setMainClass("app.zwergentakt.Main");
        t.setEntryPointName("start");
        t.setJsModuleType(JSModuleType.NONE);
        // Nicht von TeaVM kürzen lassen: seine kurzen Namen stoßen mit denen in @JSBody zusammen. Das macht esbuild.
        t.setObfuscated(false);
        t.setOptimizationLevel(TeaVMOptimizationLevel.SIMPLE);
        t.getProperties().put("java.util.Locale.available", "de_DE,en_GB,fr_FR,es_ES,it_IT,pl_PL,cs_CZ,nl_NL,pt_PT,tr_TR,uk_UA,ru_RU,ar_EG");
        t.getProperties().put("java.util.TimeZone.autodetect", "true");
        t.generate();
        t.getProblemProvider().getProblems().stream().limit(60).forEach(p -> System.out.println(p.getSeverity() + " " + p.getText() + " " + java.util.Arrays.toString(p.getParams()) + " "
                + (p.getLocation() == null ? "" : p.getLocation().getMethod())));
        System.out.println(t.getClasses().size() + " Klassen");
        if (!t.getProblemProvider().getSevereProblems().isEmpty()) System.exit(1);
    }
}
