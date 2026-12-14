package org.lucee.apm;

import net.bytebuddy.jar.asm.ClassReader;
import net.bytebuddy.jar.asm.ClassVisitor;
import net.bytebuddy.jar.asm.MethodVisitor;
import net.bytebuddy.jar.asm.Opcodes;
import net.bytebuddy.jar.asm.Type;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * An advice can be copied into the instrumented class, whatever the agent: the Elastic agent calls it, an
 * OpenTelemetry agent may inline it. What it refers to then has to be in the class loader of that class, so
 * an advice only refers to the JDK, to Lucee, to the classes it is allowed to, and not to the class that declares it.
 */
class AdviceContractTest {

    /** The classes an advice can use, they are the helpers that are injected next to the instrumented classes. */
    static final List<String> HELPERS = Arrays.asList(
        "org.lucee.apm.Tracing", "org.lucee.apm.HeaderSetter", "org.lucee.apm.Guards",
        "org.lucee.apm.LuceeErrors", "org.lucee.apm.LuceeMailContext", "org.lucee.apm.LuceeHttpMethods",
        "org.lucee.apm.LuceeHttpHeaderSetter", "org.lucee.apm.LuceeHttpEngineHeaderSetter", "org.lucee.apm.LuceeCommands", "org.lucee.apm.LuceeSources",
        "org.lucee.apm.LuceeJavaObjects");

    @Test
    void adviceClassesOnlyUseWhatTheyMay() throws Exception {
        List<String> names = LuceeVersionMatrixTest.instrumentations()
            .map(i -> i.getAdviceClassName()).collect(java.util.stream.Collectors.toList());
        assertThat(names).hasSize(22);
        List<String> problems = new java.util.ArrayList<>();
        for (String advice : names) {
            Set<String> used = referencedClasses(advice);
            used.removeIf(c -> c.startsWith("java.") || c.startsWith("javax.annotation.")
                || c.startsWith("lucee.") || c.startsWith("org.apache.http.") || c.startsWith("net.bytebuddy.asm.Advice")
                || c.equals(advice) || HELPERS.contains(c));
            problems.addAll(used.stream().map(u -> advice + " -> " + u).collect(java.util.stream.Collectors.toList()));
        }
        assertThat(problems).as("what an advice refers to, and is not a helper").isEmpty();
    }

    /** The classes the code of the class refers to: its instructions and its signatures, not its nesting. */
    private static Set<String> referencedClasses(String name) throws Exception {
        final Set<String> classes = new TreeSet<>();
        try (InputStream in = AdviceContractTest.class.getClassLoader().getResourceAsStream(name.replace('.', '/') + ".class")) {
            assertThat(in).as("the class %s of getAdviceClassName() is not on the classpath", name).isNotNull();
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String n, String desc, String sig, String[] ex) {
                    add(Type.getReturnType(desc));
                    for (Type t : Type.getArgumentTypes(desc)) {
                        add(t);
                    }
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitTypeInsn(int opcode, String type) {
                            add(Type.getObjectType(type));
                        }

                        @Override
                        public void visitFieldInsn(int opcode, String owner, String n, String d) {
                            add(Type.getObjectType(owner));
                            add(Type.getType(d));
                        }

                        @Override
                        public void visitMethodInsn(int opcode, String owner, String n, String d, boolean itf) {
                            classes.add(owner.replace('/', '.'));
                        }

                        @Override
                        public void visitLdcInsn(Object value) {
                            if (value instanceof Type) {
                                add((Type) value);
                            }
                        }
                    };
                }

                private void add(Type t) {
                    Type e = t.getSort() == Type.ARRAY ? t.getElementType() : t;
                    if (e.getSort() == Type.OBJECT) {
                        classes.add(e.getClassName());
                    }
                }
            }, 0);
        }
        return classes;
    }
}
