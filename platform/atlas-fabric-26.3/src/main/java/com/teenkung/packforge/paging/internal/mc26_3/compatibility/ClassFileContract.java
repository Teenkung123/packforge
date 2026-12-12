package com.teenkung.packforge.paging.internal.mc26_3.compatibility;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.Frame;

/** Reads optional classes as data, without defining them or running their initializers. */
final class ClassFileContract {

    private final OptionalRendererCapabilities.ClassResources resources;
    private final Map<String, ClassNode> classes = new HashMap<>();

    ClassFileContract(OptionalRendererCapabilities.ClassResources resources) {
        this.resources = Objects.requireNonNull(resources, "resources");
    }

    ClassNode requireClass(String owner) throws IOException {
        ClassNode cached = classes.get(owner);
        if (cached != null) {
            return cached;
        }
        try (InputStream input = resources.open(owner + ".class")) {
            if (input == null) {
                throw new IOException("Missing class resource: " + owner);
            }
            ClassNode parsed = new ClassNode(Opcodes.ASM9);
            try {
                new ClassReader(input).accept(parsed, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            } catch (RuntimeException failure) {
                throw new IOException("Cannot inspect class resource: " + owner, failure);
            }
            if (!owner.equals(parsed.name)) {
                throw new IOException("Class resource name differs from " + owner);
            }
            classes.put(owner, parsed);
            return parsed;
        }
    }

    void classAccess(String owner, int required, int forbidden) throws IOException {
        requireAccess(owner, requireClass(owner).access, required, forbidden);
    }

    FieldNode field(String owner, String name, String descriptor, int required, int forbidden)
            throws IOException {
        for (FieldNode field : requireClass(owner).fields) {
            if (field.name.equals(name) && field.desc.equals(descriptor)) {
                requireAccess(owner + "." + name, field.access, required, forbidden);
                return field;
            }
        }
        throw new IOException("Missing field: " + owner + "." + name + ":" + descriptor);
    }

    MethodNode method(String owner, String name, String descriptor, int required, int forbidden)
            throws IOException {
        for (MethodNode method : requireClass(owner).methods) {
            if (method.name.equals(name) && method.desc.equals(descriptor)) {
                requireAccess(owner + "." + name + descriptor, method.access, required, forbidden);
                return method;
            }
        }
        throw new IOException("Missing method: " + owner + "." + name + descriptor);
    }

    MethodNode target(String owner, String name, String descriptor) throws IOException {
        MethodNode method = method(owner, name, descriptor, 0,
                Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE);
        int returnOpcode = Type.getReturnType(descriptor).getOpcode(Opcodes.IRETURN);
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction.getOpcode() == returnOpcode) {
                return method;
            }
        }
        throw new IOException("Mixin target has no return instruction: " + owner + "." + name + descriptor);
    }

    void uniqueNamedTarget(String owner, String name) throws IOException {
        long count = requireClass(owner).methods.stream().filter(method -> method.name.equals(name)).count();
        if (count != 1) {
            throw new IOException("Mixin target name is ambiguous: " + owner + "." + name);
        }
    }

    List<AbstractInsnNode> invocation(
            MethodNode method, int opcode, String owner, String name, String descriptor
    ) throws IOException {
        ArrayList<AbstractInsnNode> matches = new ArrayList<>();
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof MethodInsnNode call
                    && call.getOpcode() == opcode && call.owner.equals(owner)
                    && call.name.equals(name) && call.desc.equals(descriptor)) {
                matches.add(call);
            }
        }
        if (matches.isEmpty()) {
            throw new IOException("Missing invocation in " + method.name + method.desc + ": "
                    + owner + "." + name + descriptor);
        }
        return matches;
    }

    List<AbstractInsnNode> fieldRead(
            MethodNode method, int opcode, String owner, String name, String descriptor
    ) throws IOException {
        ArrayList<AbstractInsnNode> matches = new ArrayList<>();
        for (AbstractInsnNode instruction : method.instructions) {
            if (instruction instanceof FieldInsnNode field
                    && field.getOpcode() == opcode && field.owner.equals(owner)
                    && field.name.equals(name) && field.desc.equals(descriptor)) {
                matches.add(field);
            }
        }
        if (matches.isEmpty()) {
            throw new IOException("Missing field anchor in " + method.name + method.desc + ": "
                    + owner + "." + name + ":" + descriptor);
        }
        return matches;
    }

    /** Mirrors an unqualified MixinExtras @Local capture at every matched injection point. */
    void uniqueLocal(
            String owner, MethodNode method, List<AbstractInsnNode> anchors, String descriptor
    ) throws IOException {
        Frame<BasicValue>[] frames;
        try {
            frames = new Analyzer<>(new ResourceTypeInterpreter()).analyze(owner, method);
        } catch (AnalyzerException failure) {
            throw new IOException("Cannot inspect locals in " + owner + "." + method.name, failure);
        }
        Type expected = Type.getType(descriptor);
        for (AbstractInsnNode anchor : anchors) {
            int instructionIndex = method.instructions.indexOf(anchor);
            Frame<BasicValue> frame = instructionIndex >= 0 && instructionIndex < frames.length
                    ? frames[instructionIndex]
                    : null;
            int matches = 0;
            if (frame != null) {
                for (int slot = 0; slot < frame.getLocals(); slot++) {
                    BasicValue local = frame.getLocal(slot);
                    if (local != null && expected.equals(local.getType())) {
                        matches++;
                    }
                }
            }
            if (matches != 1) {
                throw new IOException("Expected one captured local " + descriptor + " in "
                        + owner + "." + method.name + ", found " + matches);
            }
        }
    }

    private static void requireAccess(String member, int actual, int required, int forbidden)
            throws IOException {
        if ((actual & required) != required || (actual & forbidden) != 0) {
            throw new IOException("Incompatible access flags: " + member);
        }
    }

    /** Tracks symbolic types only; unlike SimpleVerifier, this never loads referenced classes. */
    private static final class ResourceTypeInterpreter extends BasicInterpreter {

        ResourceTypeInterpreter() {
            super(Opcodes.ASM9);
        }

        @Override
        public BasicValue newValue(Type type) {
            if (type != null && (type.getSort() == Type.OBJECT || type.getSort() == Type.ARRAY)) {
                return new BasicValue(type);
            }
            return super.newValue(type);
        }

        @Override
        public BasicValue binaryOperation(AbstractInsnNode instruction, BasicValue left, BasicValue right)
                throws AnalyzerException {
            if (instruction.getOpcode() == Opcodes.AALOAD
                    && left != null && left.getType() != null
                    && left.getType().getSort() == Type.ARRAY) {
                return newValue(Type.getType(left.getType().getDescriptor().substring(1)));
            }
            return super.binaryOperation(instruction, left, right);
        }

        @Override
        public BasicValue merge(BasicValue left, BasicValue right) {
            if (left == null || right == null) {
                return BasicValue.UNINITIALIZED_VALUE;
            }
            if (left.equals(right)) {
                return left;
            }
            if (left.isReference() && right.isReference()) {
                if (BasicInterpreter.NULL_TYPE.equals(left.getType())) {
                    return right;
                }
                if (BasicInterpreter.NULL_TYPE.equals(right.getType())) {
                    return left;
                }
                return BasicValue.REFERENCE_VALUE;
            }
            return BasicValue.UNINITIALIZED_VALUE;
        }
    }
}
