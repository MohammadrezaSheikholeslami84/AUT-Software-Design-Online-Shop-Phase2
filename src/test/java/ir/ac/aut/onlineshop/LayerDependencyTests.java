package ir.ac.aut.onlineshop;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Checks the layered structure Controller -> Service -> Repository on the real sources:
 * dependencies point one way only, and services receive repository CONTRACTS through
 * their constructors. Run from the project root.
 */
public final class LayerDependencyTests {
    private static final String ROOT = "ir.ac.aut.onlineshop.";
    private static final Path SOURCES = Path.of("src/main/java/ir/ac/aut/onlineshop");
    private static final Pattern REFERENCE =
            Pattern.compile("\\bir\\.ac\\.aut\\.onlineshop\\.([a-z]+(?:\\.memory)?)\\.");
    private static int checks;
    private static int scenarios;

    private LayerDependencyTests() {
    }

    public static void main(String[] args) throws Exception {
        run("controller depends on service and model only", () -> allowed("controller",
                List.of("controller", "service", "model")));
        run("service depends on repository contracts and model only", () -> allowed("service",
                List.of("service", "repository", "model")));
        run("repository contracts depend on the model only", () -> allowed("repository",
                List.of("repository", "model")));
        run("in-memory repositories depend on contracts and model only",
                () -> allowed("repository/memory", List.of("repository.memory", "repository", "model")));
        run("model depends on no other layer", () -> allowed("model", List.of("model")));
        run("only the composition root knows repository implementations",
                LayerDependencyTests::onlyBootstrapCreatesImplementations);
        run("services receive repository interfaces through constructors",
                LayerDependencyTests::constructorInjection);
        System.out.println("PASS: " + scenarios + " layer scenarios; " + checks + " checks");
    }

    private static void allowed(String folder, List<String> layers) {
        for (Path file : javaFiles(SOURCES.resolve(folder), folder.contains("/"))) {
            for (String layer : referencedLayers(file)) {
                if (!layers.contains(layer)) {
                    throw new AssertionError(file + " must not depend on layer " + layer);
                }
                checks++;
            }
        }
    }

    private static void onlyBootstrapCreatesImplementations() {
        for (Path file : javaFiles(SOURCES, true)) {
            boolean usesMemory = referencedLayers(file).contains("repository.memory");
            boolean allowedHere = file.startsWith(SOURCES.resolve("bootstrap"))
                    || file.startsWith(SOURCES.resolve("repository/memory"));
            if (usesMemory && !allowedHere) {
                throw new AssertionError(file + " must not reference repository.memory");
            }
            checks++;
        }
    }

    private static void constructorInjection() {
        String[] services = {"AccessControl", "AccountService", "RecoveryService",
            "CatalogService", "CartService", "InventoryService", "OrderService",
            "PaymentService", "ReviewService"};
        for (String name : services) {
            Class<?> type = load(ROOT + "service." + name);
            int repositories = 0;
            for (Constructor<?> constructor : type.getConstructors()) {
                for (Class<?> parameter : constructor.getParameterTypes()) {
                    if (parameter.getPackageName().startsWith(ROOT + "repository")) {
                        if (!parameter.isInterface()) {
                            throw new AssertionError(name + " must receive an interface, not "
                                    + parameter.getName());
                        }
                        repositories++;
                    }
                }
            }
            if (repositories == 0) {
                throw new AssertionError(name + " receives no repository through a constructor");
            }
            checks++;
            for (Field field : type.getDeclaredFields()) {
                if (field.getType().getPackageName().startsWith(ROOT + "repository")
                        && !(Modifier.isFinal(field.getModifiers()) && field.getType().isInterface())) {
                    throw new AssertionError(name + "." + field.getName()
                            + " must be a final repository interface");
                }
                checks++;
            }
        }
    }

    private static List<String> referencedLayers(Path file) {
        String source;
        try {
            source = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        List<String> layers = new ArrayList<>();
        Matcher matcher = REFERENCE.matcher(source.replaceAll("(?m)^package .*$", ""));
        while (matcher.find()) {
            String layer = matcher.group(1);
            if (!layers.contains(layer)) {
                layers.add(layer);
            }
        }
        return layers;
    }

    private static List<Path> javaFiles(Path folder, boolean recursive) {
        try (Stream<Path> files = recursive ? Files.walk(folder) : Files.list(folder)) {
            List<Path> found = files.filter(path -> path.toString().endsWith(".java")).sorted().toList();
            if (found.isEmpty()) {
                throw new AssertionError("No sources under " + folder + "; run from the project root");
            }
            return found;
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException missing) {
            throw new AssertionError("Missing class " + name, missing);
        }
    }

    private static void run(String name, Runnable scenario) {
        scenario.run();
        scenarios++;
        System.out.println("PASS: " + name);
    }
}
