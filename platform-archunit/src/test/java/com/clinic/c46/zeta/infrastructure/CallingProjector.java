package com.clinic.c46.zeta.infrastructure;

import org.axonframework.eventhandling.EventHandler;
import org.axonframework.queryhandling.QueryGateway;

public class CallingProjector {

    QueryGateway queryGateway;

    @EventHandler
    public void on(String event) {
    }
}
