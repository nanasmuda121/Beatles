package com.nanzbeatles.build;

import com.android.build.api.instrumentation.AsmClassVisitorFactory;
import com.android.build.api.instrumentation.ClassContext;
import com.android.build.api.instrumentation.ClassData;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.nio.charset.StandardCharsets;

/**
 * Build-time bytecode string encryptor for release builds only.
 * Leaves Kotlin/Java source files completely untouched while encrypting safe
 * LDC string literals across com.nanzbeatles.** using a per-build random key,
 * per-literal salts, Xorshift avalanche keystream, and CBC ciphertext feedback.
 */
public abstract class StringVaultClassVisitorFactory
        implements AsmClassVisitorFactory<StringVaultParams> {

    private static final String VAULT_INTERNAL_NAME = "com/nanzbeatles/nanas/utils/StrVault";
    private static final String VAULT_METHOD_NAME = "d";
    private static final String VAULT_METHOD_DESC = "(Ljava/lang/String;II)Ljava/lang/String;";
    private static final int MAX_UTF8_BYTES = 4096;
    private static final int MAX_LITERALS_PER_METHOD = 900;

    @Override
    public boolean isInstrumentable(ClassData classData) {
        String name = classData.getClassName();
        if (!name.startsWith("com.nanzbeatles.")) {
            return false;
        }
        if (name.equals("com.nanzbeatles.nanas.utils.StrVault")) {
            return false;
        }
        if (name.endsWith(".BuildConfig") || name.endsWith(".R") || name.contains(".R$")) {
            return false;
        }
        if (name.endsWith("$$serializer")
                || name.endsWith("_Impl") || name.contains("_Impl$")
                || name.endsWith("_Factory") || name.endsWith("_MembersInjector")
                || name.contains("_HiltModules")
                || name.startsWith("com.nanzbeatles.nanas.Hilt_")
                || name.contains("_GeneratedInjector")) {
            return false;
        }
        return true;
    }

    @Override
    public ClassVisitor createClassVisitor(ClassContext classContext, ClassVisitor nextClassVisitor) {
        final int k0 = getParameters().get().getKey0().get();
        final int k1 = getParameters().get().getKey1().get();
        final int baseChar = getParameters().get().getBaseChar().get();
        final String className = classContext.getCurrentClassData().getClassName();
        final int classHash = mix32(className.hashCode() ^ k0);

        return new ClassVisitor(Opcodes.ASM9, nextClassVisitor) {
            @Override
            public MethodVisitor visitMethod(
                    int access,
                    String name,
                    String descriptor,
                    String signature,
                    String[] exceptions
            ) {
                MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
                if (mv == null) {
                    return null;
                }
                final int methodHash = mix32(classHash ^ name.hashCode() ^ (descriptor.hashCode() * 31));
                return new MethodVisitor(Opcodes.ASM9, mv) {
                    private int literalCount = 0;
                    private boolean modified = false;

                    @Override
                    public void visitLdcInsn(Object value) {
                        if (value instanceof String str && literalCount < MAX_LITERALS_PER_METHOD) {
                            int strLen = str.length();
                            if (strLen >= 2 && strLen <= MAX_UTF8_BYTES) {
                                byte[] raw = str.getBytes(StandardCharsets.UTF_8);
                                if (raw.length >= 2 && raw.length <= MAX_UTF8_BYTES) {
                                    int idx = ++literalCount;
                                    int salt1 = mix32(methodHash + idx * 0x9E3779B9);
                                    int salt2 = mix32(classHash ^ (idx * 0x85EBCA6B) ^ k1);
                                    String encoded = encode(raw, salt1, salt2, k0, k1, baseChar);
                                    super.visitLdcInsn(encoded);
                                    super.visitLdcInsn(salt1);
                                    super.visitLdcInsn(salt2);
                                    super.visitMethodInsn(
                                            Opcodes.INVOKESTATIC,
                                            VAULT_INTERNAL_NAME,
                                            VAULT_METHOD_NAME,
                                            VAULT_METHOD_DESC,
                                            false
                                    );
                                    modified = true;
                                    return;
                                }
                            }
                        }
                        super.visitLdcInsn(value);
                    }

                    @Override
                    public void visitMaxs(int maxStack, int maxLocals) {
                        if (modified) {
                            super.visitMaxs(Math.max(maxStack + 2, 3), maxLocals);
                        } else {
                            super.visitMaxs(maxStack, maxLocals);
                        }
                    }
                };
            }
        };
    }

    static int mix32(int x) {
        x ^= (x >>> 16);
        x *= 0x7FEB352D;
        x ^= (x >>> 15);
        x *= 0x846CA68B;
        x ^= (x >>> 16);
        return x;
    }

    static String encode(byte[] raw, int salt1, int salt2, int k0, int k1, int baseChar) {
        int len = raw.length;
        char[] out = new char[len];
        int state = k0 ^ salt1 ^ ((salt2 * 0x9E3779B9) >>> 3) ^ (len * 0x85EBCA6B);
        int prev = (salt2 ^ k1) & 0xFF;
        for (int i = 0; i < len; i++) {
            state ^= (state << 13);
            state ^= (state >>> 17);
            state ^= (state << 5);
            int ks = (state ^ (state >>> 11) ^ (i * 0x27D4EB2D)) & 0xFF;
            int p = raw[i] & 0xFF;
            int cb = (p ^ ks ^ prev) & 0xFF;
            out[i] = (char) (baseChar + cb);
            prev = cb;
            state += k1 + (cb << 1);
        }
        return new String(out);
    }
}
