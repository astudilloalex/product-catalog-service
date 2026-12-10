package com.alexastudillo.productcatalog.integration;

import io.quarkus.test.junit.QuarkusTestProfile;

public class InfrastructureProfile implements QuarkusTestProfile {
    @Override
    public String getConfigProfile() {
        return "integration";
    }
}
