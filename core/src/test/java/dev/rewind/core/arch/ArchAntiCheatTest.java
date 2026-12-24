package dev.rewind.core.arch;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;


import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * TC-F0-M1-03: ArchUnit anti-cheat guard (INV-01 + :vulkan-bridge isolation).
 * Runs under Gradle (ArchUnit on the test classpath). The local ECJ harness
 * skips this package (see tools/localtest/run_tests.sh) and enforces the same
 * rules with a source-level scan instead (SourceAntiCheatScanTest).
 */
class ArchAntiCheatTest {

    private static JavaClasses importAll() {
        return new ClassFileImporter().importPackages("dev.rewind");
    }

    // Only production classes are constrained: the anti-cheat scanners and
    // guard TESTS legitimately name the forbidden packages (they assert the
    // ban). The source-level scan (SourceAntiCheatScanTest) mirrors this.

    @Test
    void noNetworkPacketInterception() {
        JavaClasses classes = importAll();
        noClasses().that().haveSimpleNameNotEndingWith("Test").should()
                .dependOnClassesThat().resideInAnyPackage("io.netty..").check(classes);
        noClasses().that().haveSimpleNameNotEndingWith("Test").should()
                .dependOnClassesThat().resideInAnyPackage("net.minecraft.network..")
                .check(classes);
        noClasses().that().haveSimpleNameNotEndingWith("Test").should()
                .dependOnClassesThat()
                // anchored to REAL network classes so our own enums
                // (e.g. LiveFreecamGuard$ConnectionState) never false-positive
                .haveNameMatching(".*(ClientConnection|ClientCommonPacketListenerImpl|"
                        + "ClientPlayNetworkHandler|PacketDecoder|PacketEncoder)$")
                .check(classes);
    }

    @Test
    void vulkanBridgeNeverTouchesOpenGL() {
        JavaClasses classes = importAll();
        noClasses().that().haveSimpleNameNotEndingWith("Test").should()
                .dependOnClassesThat().resideInAnyPackage("org.lwjgl.opengl..")
                .check(classes);
    }

    @Test
    void coreStaysPure() {
        JavaClasses classes = new ClassFileImporter().importPackages("dev.rewind.core");
        noClasses().that().haveSimpleNameNotEndingWith("Test").should()
                .dependOnClassesThat()
                .resideInAnyPackage("net.minecraft..", "com.mojang..", "org.lwjgl..")
                .check(classes);
    }
}
