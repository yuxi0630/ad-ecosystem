package com.adplatform.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class InterestOwnershipMigration implements ApplicationRunner {
    private final InterestService interests;

    public InterestOwnershipMigration(InterestService interests) { this.interests = interests; }

    @Override public void run(ApplicationArguments args) { interests.migrateLegacyProfiles(); }
}
