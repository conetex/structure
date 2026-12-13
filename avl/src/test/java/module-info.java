module com.conetex.structure.avl.test {
    requires com.conetex.structure.avl;
    requires org.junit.jupiter.api;
    requires org.junit.platform.commons;
    requires org.eclipse.collections.api;
    requires org.eclipse.collections.impl;

    // allow JUnit to reflect into the test classes in these test packages
    opens com.conetex.structure.avl.test
            to org.junit.platform.commons, org.junit.jupiter.api;

    opens com.conetex.structure.avl.test.stress
            to org.junit.platform.commons, org.junit.jupiter.api;

    opens com.conetex.structure.avl.analysis
            to org.junit.platform.commons, org.junit.jupiter.api;

    opens com.conetex.structure.avl.benchmark
            to org.junit.platform.commons, org.junit.jupiter.api;
}