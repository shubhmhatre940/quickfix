package com.quickfix.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.Entity;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RestController;

class ModularArchitectureTest {

    private static final List<String> DOMAIN_MODULES = List.of(
            "identity",
            "whatsapp",
            "catalogue",
            "pricing",
            "configpolicy",
            "technician",
            "presence",
            "tracking",
            "dispatch",
            "booking",
            "quotation",
            "directpayment",
            "commissionledger",
            "weeklyremittance",
            "warranty",
            "retention",
            "admin",
            "audit");

    private static JavaClasses importedClasses;

    @BeforeAll
    static void importClasses() {
        importedClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.quickfix");
    }

    @Test
    void modulesMustNeverImportAnotherModulesRepositoriesOrInternalLayers() {
        for (String module : DOMAIN_MODULES) {
            String modulePackage = "com.quickfix." + module + "..";
            for (String otherModule : DOMAIN_MODULES) {
                if (module.equals(otherModule)) {
                    continue;
                }
                noClasses()
                        .that()
                        .resideInAPackage(modulePackage)
                        .should()
                        .dependOnClassesThat()
                        .resideInAnyPackage(
                                "com.quickfix." + otherModule + ".repository..",
                                "com.quickfix." + otherModule + ".domain..",
                                "com.quickfix." + otherModule + ".application..",
                                "com.quickfix." + otherModule + ".web..")
                        .allowEmptyShould(true)
                        .because("Module '"
                                + module
                                + "' must only communicate with '"
                                + otherModule
                                + "' via com.quickfix."
                                + otherModule
                                + ".api.. interfaces or domain events")
                        .check(importedClasses);
            }
        }
    }

    @Test
    void controllersMustNotDependOnRepositoriesOrDomainEntities() {
        noClasses()
                .that()
                .resideInAPackage("..web..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("..repository..", "..domain..")
                .allowEmptyShould(true)
                .because("Dependency direction must be controller -> application service -> domain -> repository")
                .check(importedClasses);
    }

    @Test
    void domainLayerMustNotDependOnWebApplicationOrRepositoryLayers() {
        noClasses()
                .that()
                .resideInAPackage("..domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("..web..", "..application..", "..repository..")
                .allowEmptyShould(true)
                .because("Domain layer must stay free of web, application, and repository dependencies")
                .check(importedClasses);
    }

    @Test
    void repositoriesMustNotDependOnWebOrApplicationLayers() {
        noClasses()
                .that()
                .resideInAPackage("..repository..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("..web..", "..application..")
                .allowEmptyShould(true)
                .because("Repositories/adapters must never depend upward on application or web layers")
                .check(importedClasses);
    }

    @Test
    void fieldInjectionIsForbidden() {
        fields().should()
                .notBeAnnotatedWith(Autowired.class)
                .because("Constructor injection only is mandated by docs/ENGINEERING_RULES.md")
                .check(importedClasses);
    }

    @Test
    void controllersMustNotExposeJpaEntities() {
        noClasses()
                .that()
                .areAnnotatedWith(RestController.class)
                .should()
                .dependOnClassesThat()
                .areAnnotatedWith(Entity.class)
                .allowEmptyShould(true)
                .because("Controllers must use explicit DTOs and never expose or accept JPA entities")
                .check(importedClasses);
    }

    @Test
    void repositoriesMustLiveInRepositoryPackages() {
        classes()
                .that()
                .haveSimpleNameEndingWith("Repository")
                .should()
                .resideInAPackage("..repository..")
                .allowEmptyShould(true)
                .check(importedClasses);
    }
}
