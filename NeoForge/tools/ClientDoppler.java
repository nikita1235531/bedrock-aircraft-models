import java.nio.file.*;
import java.util.zip.*;
import org.objectweb.asm.*;

/** Limit the MIT-licensed Doppler 1.2.4 entry point to physical clients in the shared mod JAR. */
public class ClientDoppler {
    public static void main(String[] args) throws Exception {
        try (var in = new ZipInputStream(Files.newInputStream(Path.of(args[0])));
             var out = new ZipOutputStream(Files.newOutputStream(Path.of(args[1])))) {
            for (ZipEntry file; (file = in.getNextEntry()) != null;) {
                var bytes = in.readAllBytes();
                if (file.getName().equals("im/aether/doppler/loaders/DopplerNeo.class")) {
                    var reader = new ClassReader(bytes);
                    var writer = new ClassWriter(reader, 0);
                    reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                        @Override public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                            var annotation = super.visitAnnotation(desc, visible);
                            if (desc.equals("Lnet/neoforged/fml/common/Mod;")) {
                                var dist = annotation.visitArray("dist");
                                dist.visitEnum(null, "Lnet/neoforged/api/distmarker/Dist;", "CLIENT");
                                dist.visitEnd();
                            }
                            return annotation;
                        }
                    }, 0);
                    bytes = writer.toByteArray();
                }
                var entry = new ZipEntry(file.getName());
                entry.setTime(0);
                out.putNextEntry(entry);
                out.write(bytes);
                out.closeEntry();
            }
        }
    }
}
