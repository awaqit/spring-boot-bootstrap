package com.alphapaysa.alphapayBootstrap.bdd;

import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

/**
 * Entry point for running the full Cucumber acceptance suite from an IDE.
 * From the command line use: ./gradlew cucumberTest
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features")
public class CucumberSuite {}
