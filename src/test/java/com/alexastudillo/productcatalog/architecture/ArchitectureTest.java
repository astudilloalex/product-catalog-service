package com.alexastudillo.productcatalog.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "com.alexastudillo.productcatalog", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {
    @ArchTest
    static final ArchRule pureDomain = classes().that().resideInAPackage("..domain..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "..domain..");

    @ArchTest
    static final ArchRule inwardApplication = noClasses().that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage("com.alexastudillo.productcatalog.api..", "com.alexastudillo.productcatalog.infrastructure..");

    @ArchTest
    static final ArchRule independentAdapters = noClasses().that().resideInAPackage("com.alexastudillo.productcatalog.api..")
            .should().dependOnClassesThat().resideInAPackage("com.alexastudillo.productcatalog.infrastructure..");

    @ArchTest
    static final ArchRule independentInfrastructure = noClasses().that().resideInAPackage("com.alexastudillo.productcatalog.infrastructure..")
            .should().dependOnClassesThat().resideInAPackage("com.alexastudillo.productcatalog.api..");

    @ArchTest
    static final ArchRule persistenceOutsideDomain = noClasses().that().resideInAnyPackage("..domain..", "..application..", "com.alexastudillo.productcatalog.api..")
            .should().dependOnClassesThat().resideInAnyPackage("jakarta.persistence..", "io.quarkus.hibernate..");
}
