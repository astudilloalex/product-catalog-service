package com.alexastudillo.productcatalog.infrastructure;

import java.time.Duration;

record DatabaseTimeoutPolicy(Duration lock,Duration statement,Duration operation) {
    DatabaseTimeoutPolicy {
        var minimum=Duration.ofMillis(1);var maximum=Duration.ofMinutes(5);
        if(lock.compareTo(minimum)<0 || statement.compareTo(lock)<0 || operation.compareTo(statement)<0
                || operation.compareTo(maximum)>0) throw new IllegalArgumentException("Invalid database timeout policy");
    }
    String lockSetting() { return lock.toMillis()+"ms"; }
    String statementSetting() { return statement.toMillis()+"ms"; }
    String operationSetting() { return operation.toMillis()+"ms"; }
}
