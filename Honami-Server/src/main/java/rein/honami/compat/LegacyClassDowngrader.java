package rein.honami.compat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.RecordComponentNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Best-effort translator from newer class-file versions to Java 8 bytecode.
 *
 * <p>This does not pretend to be a general Java 9+ runtime. It handles the
 * features that are bytecode-level and can be lowered safely:</p>
 *
 * <ul>
 *   <li>older class-file version</li>
 *   <li>invokedynamic string concatenation (Java 9+)</li>
 *   <li>records (Java 16+), including generated equals/hashCode/toString</li>
 *   <li>nestmates (Java 11+) and private interface methods (Java 9+)</li>
 * </ul>
 *
 * <p>Anything that needs a Java 9+ runtime API, pattern-matching
 * {@code invokedynamic}, dynamic constants, or a newer bootstrap is rejected
 * with a clear message instead of being loaded half-broken.</p>
 */
final class LegacyClassDowngrader {

    private LegacyClassDowngrader() {
    }

    static byte[] downgrade(String className, byte[] classBytes, ClassLoader loader, PluginJarInfo jar)
            throws PluginCompatibilityException {
        ClassReader reader = new ClassReader(classBytes);
        ClassNode node = new ClassNode(Opcodes.ASM9);
        reader.accept(node, ClassReader.SKIP_FRAMES);

        if ((node.access & Opcodes.ACC_MODULE) != 0) {
            throw new PluginCompatibilityException("module-info classes cannot run on Java 8");
        }

        Set<String> privateInterfaceMethods = privateInterfaceMethods(node);
        handleRecord(node);
        handleNest(node, jar);

        if (!privateInterfaceMethods.isEmpty()) {
            widenPrivateInterfaceMethods(node);
            rewritePrivateInterfaceCalls(node);
        }

        for (MethodNode method : node.methods) {
            transformMethod(node, method);
        }

        node.version = Opcodes.V1_8;
        node.permittedSubclasses = null;
        node.nestHostClass = null;
        node.nestMembers = null;

        ClassWriter writer = new PluginClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS, jar);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void handleRecord(ClassNode node) throws PluginCompatibilityException {
        boolean recordSuper = "java/lang/Record".equals(node.superName);
        boolean recordFlag = (node.access & Opcodes.ACC_RECORD) != 0;
        if (!recordSuper && !recordFlag && node.recordComponents == null) {
            return;
        }

        List<RecordComponentNode> components = node.recordComponents;
        if (components == null || components.isEmpty()) {
            components = new ArrayList<RecordComponentNode>();
            for (FieldNode field : node.fields) {
                if ((field.access & Opcodes.ACC_STATIC) == 0 && (field.access & Opcodes.ACC_SYNTHETIC) == 0) {
                    components.add(new RecordComponentNode(field.name, field.desc, field.signature));
                }
            }
        }

        node.recordComponents = null;
        node.access &= ~Opcodes.ACC_RECORD;
        if (recordSuper) {
            node.superName = "java/lang/Object";
            replaceRecordConstructorCalls(node);
        }

        for (MethodNode method : node.methods) {
            if (!hasObjectMethodsBootstrap(method)) {
                continue;
            }
            if ("hashCode".equals(method.name) && "()I".equals(method.desc)) {
                generateHashCode(node, method, components);
            } else if ("equals".equals(method.name) && "(Ljava/lang/Object;)Z".equals(method.desc)) {
                generateEquals(node, method, components);
            } else if ("toString".equals(method.name) && "()Ljava/lang/String;".equals(method.desc)) {
                generateToString(node, method, components);
            } else {
                throw new PluginCompatibilityException("record helper is used in unsupported method "
                        + method.name + method.desc);
            }
        }
    }

    private static void replaceRecordConstructorCalls(ClassNode node) {
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.getOpcode() == Opcodes.INVOKESPECIAL && "java/lang/Record".equals(call.owner)
                        && "<init>".equals(call.name)) {
                    call.owner = "java/lang/Object";
                }
            }
        }
    }

    private static boolean hasObjectMethodsBootstrap(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof InvokeDynamicInsnNode) {
                Handle handle = ((InvokeDynamicInsnNode) insn).bsm;
                if ("java/lang/runtime/ObjectMethods".equals(handle.getOwner())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void generateEquals(ClassNode node, MethodNode method, List<RecordComponentNode> components) {
        resetMethod(method);

        InsnList insn = method.instructions;
        LabelNode isTrue = new LabelNode();
        LabelNode checkType = new LabelNode();
        LabelNode isFalse = new LabelNode();

        insn.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insn.add(new VarInsnNode(Opcodes.ALOAD, 1));
        insn.add(new JumpInsnNode(Opcodes.IF_ACMPEQ, isTrue));

        insn.add(new VarInsnNode(Opcodes.ALOAD, 1));
        insn.add(new JumpInsnNode(Opcodes.IFNONNULL, checkType));
        insn.add(new InsnNode(Opcodes.ICONST_0));
        insn.add(new InsnNode(Opcodes.IRETURN));

        insn.add(checkType);
        insn.add(new VarInsnNode(Opcodes.ALOAD, 0));
        insn.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/Object", "getClass",
                "()Ljava/lang/Class;", false));
        insn.add(new VarInsnNode(Opcodes.ALOAD, 1));
        insn.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/Object", "getClass",
                "()Ljava/lang/Class;", false));
        insn.add(new JumpInsnNode(Opcodes.IF_ACMPNE, isFalse));

        if (!components.isEmpty()) {
            insn.add(new VarInsnNode(Opcodes.ALOAD, 1));
            insn.add(new TypeInsnNode(Opcodes.CHECKCAST, node.name));
            insn.add(new VarInsnNode(Opcodes.ASTORE, 2));

            for (RecordComponentNode component : components) {
                Type type = Type.getType(component.descriptor);

                insn.add(new VarInsnNode(Opcodes.ALOAD, 0));
                insn.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, component.name, component.descriptor));
                box(insn, type);

                insn.add(new VarInsnNode(Opcodes.ALOAD, 2));
                insn.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, component.name, component.descriptor));
                box(insn, type);

                insn.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/util/Objects", "equals",
                        "(Ljava/lang/Object;Ljava/lang/Object;)Z", false));
                insn.add(new JumpInsnNode(Opcodes.IFEQ, isFalse));
            }
        }

        insn.add(new InsnNode(Opcodes.ICONST_1));
        insn.add(new InsnNode(Opcodes.IRETURN));
        insn.add(isFalse);
        insn.add(new InsnNode(Opcodes.ICONST_0));
        insn.add(new InsnNode(Opcodes.IRETURN));
        insn.add(isTrue);
        insn.add(new InsnNode(Opcodes.ICONST_1));
        insn.add(new InsnNode(Opcodes.IRETURN));

        method.maxLocals = Math.max(method.maxLocals, 3);
    }

    private static void generateHashCode(ClassNode node, MethodNode method, List<RecordComponentNode> components) {
        resetMethod(method);

        InsnList insn = method.instructions;
        if (components.isEmpty()) {
            insn.add(new InsnNode(Opcodes.ICONST_0));
        } else {
            int resultLocal = 1;
            insn.add(new InsnNode(Opcodes.ICONST_0));
            insn.add(new VarInsnNode(Opcodes.ISTORE, resultLocal));

            for (RecordComponentNode component : components) {
                insn.add(new VarInsnNode(Opcodes.ILOAD, resultLocal));
                pushInt(insn, 31);
                insn.add(new InsnNode(Opcodes.IMUL));

                insn.add(new VarInsnNode(Opcodes.ALOAD, 0));
                insn.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, component.name, component.descriptor));
                box(insn, Type.getType(component.descriptor));
                insn.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/util/Objects", "hashCode",
                        "(Ljava/lang/Object;)I", false));
                insn.add(new InsnNode(Opcodes.IADD));

                insn.add(new VarInsnNode(Opcodes.ISTORE, resultLocal));
            }

            insn.add(new VarInsnNode(Opcodes.ILOAD, resultLocal));
            method.maxLocals = Math.max(method.maxLocals, 2);
        }
        insn.add(new InsnNode(Opcodes.IRETURN));

        method.maxLocals = Math.max(method.maxLocals, 1);
    }

    private static void generateToString(ClassNode node, MethodNode method, List<RecordComponentNode> components) {
        resetMethod(method);

        InsnList insn = method.instructions;
        int builderLocal = 1;

        insn.add(new TypeInsnNode(Opcodes.NEW, "java/lang/StringBuilder"));
        insn.add(new InsnNode(Opcodes.DUP));
        insn.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false));
        insn.add(new VarInsnNode(Opcodes.ASTORE, builderLocal));

        insn.add(new VarInsnNode(Opcodes.ALOAD, builderLocal));
        insn.add(new LdcInsnNode(simpleName(node.name) + "["));
        insn.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append",
                "(Ljava/lang/String;)Ljava/lang/StringBuilder;", false));
        insn.add(new InsnNode(Opcodes.POP));

        for (int i = 0; i < components.size(); i++) {
            RecordComponentNode component = components.get(i);

            insn.add(new VarInsnNode(Opcodes.ALOAD, builderLocal));
            insn.add(new LdcInsnNode((i == 0 ? "" : ", ") + component.name + "="));
            insn.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append",
                    "(Ljava/lang/String;)Ljava/lang/StringBuilder;", false));
            insn.add(new InsnNode(Opcodes.POP));

            insn.add(new VarInsnNode(Opcodes.ALOAD, builderLocal));
            insn.add(new VarInsnNode(Opcodes.ALOAD, 0));
            insn.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, component.name, component.descriptor));
            Type type = Type.getType(component.descriptor);
            insn.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/String", "valueOf",
                    stringValueOfDescriptor(type), false));
            insn.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append",
                    "(Ljava/lang/String;)Ljava/lang/StringBuilder;", false));
            insn.add(new InsnNode(Opcodes.POP));
        }

        insn.add(new VarInsnNode(Opcodes.ALOAD, builderLocal));
        insn.add(new LdcInsnNode("]"));
        insn.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append",
                "(Ljava/lang/String;)Ljava/lang/StringBuilder;", false));
        insn.add(new InsnNode(Opcodes.POP));

        insn.add(new VarInsnNode(Opcodes.ALOAD, builderLocal));
        insn.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "toString",
                "()Ljava/lang/String;", false));
        insn.add(new InsnNode(Opcodes.ARETURN));

        method.maxLocals = Math.max(method.maxLocals, 2);
    }

    private static void resetMethod(MethodNode method) {
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        if (method.localVariables != null) {
            method.localVariables.clear();
        }
        method.visibleLocalVariableAnnotations = null;
        method.invisibleLocalVariableAnnotations = null;
        method.maxStack = 0;
    }

    private static void handleNest(ClassNode node, PluginJarInfo jar) {
        Set<String> nest = jar == null ? null : jar.nestMembers(node.name);
        if (nest == null && (node.nestHostClass != null || (node.nestMembers != null && !node.nestMembers.isEmpty()))) {
            nest = new HashSet<String>();
            nest.add(node.name);
            if (node.nestHostClass != null) {
                nest.add(node.nestHostClass);
            }
            if (node.nestMembers != null) {
                nest.addAll(node.nestMembers);
            }
        }

        if (nest == null) {
            return;
        }

        widenNestMembers(node);

        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.getOpcode() != Opcodes.INVOKESPECIAL || "<init>".equals(call.name)
                        || call.owner.equals(node.name) || !nest.contains(call.owner)
                        || call.owner.equals(node.superName)) {
                    continue;
                }

                boolean ownerIsInterface = jar != null ? jar.isInterface(call.owner) : call.itf;
                call.setOpcode(ownerIsInterface ? Opcodes.INVOKEINTERFACE : Opcodes.INVOKEVIRTUAL);
                call.itf = ownerIsInterface;
            }
        }

        node.nestHostClass = null;
        node.nestMembers = null;
    }

    private static void widenNestMembers(ClassNode node) {
        for (FieldNode field : node.fields) {
            if ((field.access & Opcodes.ACC_PRIVATE) != 0) {
                field.access = (field.access & ~Opcodes.ACC_PRIVATE) | Opcodes.ACC_PUBLIC;
            }
        }
        for (MethodNode method : node.methods) {
            if ((method.access & Opcodes.ACC_PRIVATE) != 0) {
                method.access = (method.access & ~Opcodes.ACC_PRIVATE) | Opcodes.ACC_PUBLIC;
            }
        }
    }

    private static Set<String> privateInterfaceMethods(ClassNode node) {
        Set<String> methods = new HashSet<String>();
        if ((node.access & Opcodes.ACC_INTERFACE) == 0) {
            return methods;
        }
        for (MethodNode method : node.methods) {
            if ((method.access & Opcodes.ACC_PRIVATE) != 0) {
                methods.add(method.name + method.desc);
            }
        }
        return methods;
    }

    private static void widenPrivateInterfaceMethods(ClassNode node) {
        for (MethodNode method : node.methods) {
            if ((method.access & Opcodes.ACC_PRIVATE) != 0) {
                method.access = (method.access & ~Opcodes.ACC_PRIVATE) | Opcodes.ACC_PUBLIC;
            }
        }
    }

    private static void rewritePrivateInterfaceCalls(ClassNode node) {
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.getOpcode() == Opcodes.INVOKESPECIAL && call.owner.equals(node.name)
                        && !"<init>".equals(call.name) && !"<clinit>".equals(call.name)) {
                    call.setOpcode(Opcodes.INVOKEINTERFACE);
                    call.itf = true;
                }
            }
        }
    }

    private static void transformMethod(ClassNode node, MethodNode method) throws PluginCompatibilityException {
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; ) {
            AbstractInsnNode next = insn.getNext();

            if (insn instanceof InvokeDynamicInsnNode) {
                InvokeDynamicInsnNode dynamic = (InvokeDynamicInsnNode) insn;
                String owner = dynamic.bsm.getOwner();

                if ("java/lang/invoke/StringConcatFactory".equals(owner)) {
                    InsnList replacement = buildStringConcat(method, dynamic);
                    method.instructions.insertBefore(insn, replacement);
                    method.instructions.remove(insn);
                } else if ("java/lang/runtime/ObjectMethods".equals(owner)) {
                    throw new PluginCompatibilityException(
                            "record helper is used outside a supported record method");
                } else if ("java/lang/runtime/SwitchBootstraps".equals(owner)) {
                    throw new PluginCompatibilityException(
                            "uses a Java 21 pattern-matching switch");
                } else if ("java/lang/invoke/ConstantBootstraps".equals(owner)) {
                    throw new PluginCompatibilityException("uses dynamic constants");
                }

                for (Object argument : dynamic.bsmArgs) {
                    if (argument instanceof org.objectweb.asm.ConstantDynamic) {
                        throw new PluginCompatibilityException("uses dynamic constants");
                    }
                }
            } else if (insn instanceof MethodInsnNode) {
                LegacyApiShims.remap((MethodInsnNode) insn);
            } else if (insn instanceof LdcInsnNode
                    && ((LdcInsnNode) insn).cst instanceof org.objectweb.asm.ConstantDynamic) {
                throw new PluginCompatibilityException("uses dynamic constants");
            }

            insn = next;
        }
    }

    private static InsnList buildStringConcat(MethodNode method, InvokeDynamicInsnNode dynamic)
            throws PluginCompatibilityException {
        Type[] arguments = Type.getArgumentTypes(dynamic.desc);
        InsnList insn = new InsnList();

        int nextLocal = method.maxLocals;
        int[] slots = new int[arguments.length];
        for (int i = 0; i < arguments.length; i++) {
            slots[i] = nextLocal;
            nextLocal += arguments[i].getSize();
        }
        method.maxLocals = Math.max(method.maxLocals, nextLocal);

        for (int i = arguments.length - 1; i >= 0; i--) {
            insn.add(new VarInsnNode(arguments[i].getOpcode(Opcodes.ISTORE), slots[i]));
        }

        pushInt(insn, arguments.length);
        insn.add(new TypeInsnNode(Opcodes.ANEWARRAY, "java/lang/Object"));
        for (int i = 0; i < arguments.length; i++) {
            insn.add(new InsnNode(Opcodes.DUP));
            pushInt(insn, i);
            insn.add(new VarInsnNode(arguments[i].getOpcode(Opcodes.ILOAD), slots[i]));
            box(insn, arguments[i]);
            insn.add(new InsnNode(Opcodes.AASTORE));
        }

        String recipe;
        Object[] constants;
        if ("makeConcat".equals(dynamic.name)) {
            StringBuilder builder = new StringBuilder(arguments.length);
            for (int i = 0; i < arguments.length; i++) {
                builder.append('\u0001');
            }
            recipe = builder.toString();
            constants = new Object[0];
        } else if ("makeConcatWithConstants".equals(dynamic.name)) {
            if (dynamic.bsmArgs.length == 0 || !(dynamic.bsmArgs[0] instanceof String)) {
                throw new PluginCompatibilityException("invalid Java 9 string-concatenation recipe");
            }
            recipe = (String) dynamic.bsmArgs[0];
            constants = new Object[dynamic.bsmArgs.length - 1];
            System.arraycopy(dynamic.bsmArgs, 1, constants, 0, constants.length);
        } else {
            throw new PluginCompatibilityException("unsupported string-concatenation bootstrap " + dynamic.name);
        }

        insn.add(new LdcInsnNode(recipe));

        pushInt(insn, constants.length);
        insn.add(new TypeInsnNode(Opcodes.ANEWARRAY, "java/lang/Object"));
        for (int i = 0; i < constants.length; i++) {
            insn.add(new InsnNode(Opcodes.DUP));
            pushInt(insn, i);
            pushConstant(insn, constants[i]);
            insn.add(new InsnNode(Opcodes.AASTORE));
        }

        insn.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "rein/honami/compat/LegacyStringConcat", "concat",
                "([Ljava/lang/Object;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;", false));
        return insn;
    }

    private static void pushConstant(InsnList insn, Object value) throws PluginCompatibilityException {
        if (value instanceof Integer) {
            pushInt(insn, (Integer) value);
        } else if (value instanceof Byte || value instanceof Short || value instanceof Boolean) {
            pushInt(insn, ((Number) asNumber(value)).intValue());
        } else if (value instanceof Character) {
            pushInt(insn, (Character) value);
        } else if (value instanceof Long || value instanceof Float || value instanceof Double || value instanceof String) {
            insn.add(new LdcInsnNode(value));
        } else if (value instanceof Type || value instanceof Handle) {
            insn.add(new LdcInsnNode(value));
        } else if (value == null) {
            insn.add(new InsnNode(Opcodes.ACONST_NULL));
        } else {
            throw new PluginCompatibilityException("unsupported string-concatenation constant "
                    + value.getClass().getName());
        }
    }

    private static Number asNumber(Object value) {
        if (value instanceof Boolean) {
            return ((Boolean) value) ? 1 : 0;
        }
        return (Number) value;
    }

    private static void pushInt(InsnList insn, int value) {
        if (value >= -1 && value <= 5) {
            insn.add(new InsnNode(Opcodes.ICONST_0 + value));
        } else if (value >= Byte.MIN_VALUE && value <= Byte.MAX_VALUE) {
            insn.add(new IntInsnNode(Opcodes.BIPUSH, value));
        } else if (value >= Short.MIN_VALUE && value <= Short.MAX_VALUE) {
            insn.add(new IntInsnNode(Opcodes.SIPUSH, value));
        } else {
            insn.add(new LdcInsnNode(value));
        }
    }

    private static void box(InsnList insn, Type type) {
        String owner;
        String descriptor;
        switch (type.getSort()) {
            case Type.BOOLEAN:
                owner = "java/lang/Boolean";
                descriptor = "(Z)Ljava/lang/Boolean;";
                break;
            case Type.CHAR:
                owner = "java/lang/Character";
                descriptor = "(C)Ljava/lang/Character;";
                break;
            case Type.BYTE:
                owner = "java/lang/Byte";
                descriptor = "(B)Ljava/lang/Byte;";
                break;
            case Type.SHORT:
                owner = "java/lang/Short";
                descriptor = "(S)Ljava/lang/Short;";
                break;
            case Type.INT:
                owner = "java/lang/Integer";
                descriptor = "(I)Ljava/lang/Integer;";
                break;
            case Type.LONG:
                owner = "java/lang/Long";
                descriptor = "(J)Ljava/lang/Long;";
                break;
            case Type.FLOAT:
                owner = "java/lang/Float";
                descriptor = "(F)Ljava/lang/Float;";
                break;
            case Type.DOUBLE:
                owner = "java/lang/Double";
                descriptor = "(D)Ljava/lang/Double;";
                break;
            default:
                return;
        }
        insn.add(new MethodInsnNode(Opcodes.INVOKESTATIC, owner, "valueOf", descriptor, false));
    }

    private static String stringValueOfDescriptor(Type type) {
        switch (type.getSort()) {
            case Type.BOOLEAN:
                return "(Z)Ljava/lang/String;";
            case Type.CHAR:
                return "(C)Ljava/lang/String;";
            case Type.BYTE:
            case Type.SHORT:
            case Type.INT:
                return "(I)Ljava/lang/String;";
            case Type.LONG:
                return "(J)Ljava/lang/String;";
            case Type.FLOAT:
                return "(F)Ljava/lang/String;";
            case Type.DOUBLE:
                return "(D)Ljava/lang/String;";
            case Type.ARRAY:
                return "(Ljava/lang/Object;)Ljava/lang/String;";
            default:
                return "(Ljava/lang/Object;)Ljava/lang/String;";
        }
    }

    private static String simpleName(String internalName) {
        int slash = internalName.lastIndexOf('/');
        String name = slash < 0 ? internalName : internalName.substring(slash + 1);
        int dollar = name.lastIndexOf('$');
        return dollar < 0 ? name : name.substring(dollar + 1);
    }

    private static final class PluginClassWriter extends ClassWriter {
        private final PluginJarInfo jar;

        PluginClassWriter(int flags, PluginJarInfo jar) {
            super(flags);
            this.jar = jar;
        }

        @Override
        protected String getCommonSuperClass(String type1, String type2) {
            if (type1.equals(type2)) {
                return type1;
            }
            if (jar != null) {
                return jar.getCommonSuperClass(type1, type2);
            }
            return "java/lang/Object";
        }
    }

    static final class PluginCompatibilityException extends Exception {
        private static final long serialVersionUID = 1L;

        PluginCompatibilityException(String message) {
            super(message);
        }
    }
}
