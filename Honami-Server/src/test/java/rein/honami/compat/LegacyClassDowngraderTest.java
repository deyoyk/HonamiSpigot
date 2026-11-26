package rein.honami.compat;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.Method;
import java.util.Arrays;

import org.junit.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public class LegacyClassDowngraderTest {

    private static final Handle STRING_CONCAT = new Handle(
            Opcodes.H_INVOKESTATIC,
            "java/lang/invoke/StringConcatFactory",
            "makeConcatWithConstants",
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                    + "Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/invoke/CallSite;",
            false);

    @Test
    public void translatesStringConcatAndJava9ListFactory() throws Exception {
        byte[] original = generateSample();
        byte[] translated = LegacyClassDowngrader.downgrade("compat.GeneratedSample", original,
                getClass().getClassLoader(), null);

        assertEquals("translated class should target Java 8", 52, ((translated[6] & 0xFF) << 8) | (translated[7] & 0xFF));

        Class<?> type = new ClassLoader() {
            Class<?> define(byte[] bytes) {
                return defineClass(null, bytes, 0, bytes.length);
            }
        }.define(translated);

        Method concat = type.getMethod("concat", String.class, int.class);
        assertEquals("x-3", concat.invoke(null, "x", 3));

        Method list = type.getMethod("list");
        assertEquals(Arrays.asList("a", "b"), list.invoke(null));
    }

    private static byte[] generateSample() {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "compat/GeneratedSample", null, "java/lang/Object", null);

        MethodVisitor concat = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "concat",
                "(Ljava/lang/String;I)Ljava/lang/String;", null, null);
        concat.visitCode();
        concat.visitVarInsn(Opcodes.ALOAD, 0);
        concat.visitVarInsn(Opcodes.ILOAD, 1);
        concat.visitInvokeDynamicInsn("makeConcatWithConstants", "(Ljava/lang/String;I)Ljava/lang/String;",
                STRING_CONCAT, "\u0001-\u0001");
        concat.visitInsn(Opcodes.ARETURN);
        concat.visitMaxs(0, 0);
        concat.visitEnd();

        MethodVisitor list = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "list",
                "()Ljava/util/List;", null, null);
        list.visitCode();
        list.visitLdcInsn("a");
        list.visitLdcInsn("b");
        list.visitMethodInsn(Opcodes.INVOKESTATIC, "java/util/List", "of",
                "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/List;", true);
        list.visitInsn(Opcodes.ARETURN);
        list.visitMaxs(0, 0);
        list.visitEnd();

        writer.visitEnd();
        return writer.toByteArray();
    }
}
