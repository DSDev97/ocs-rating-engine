package com.telco_ocs.OCS.grpc.handlers;

public interface CCRRequestHandler<REQ, RES> {
    RES handle(REQ request);
}
