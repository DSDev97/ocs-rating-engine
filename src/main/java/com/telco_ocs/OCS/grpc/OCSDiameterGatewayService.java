package com.telco_ocs.OCS.grpc;

import com.telco_ocs.OCS.grpc.handlers.CCRRequestHandler;
import com.telecom.ocs.grpc.*;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;

@GrpcService
@RequiredArgsConstructor
@Slf4j
public class OCSDiameterGatewayService extends OCSDiameterGatewayGrpc.OCSDiameterGatewayImplBase {

    private final CCRRequestHandler<CCRInitialRequest, CCAInitialResponse> ccrInitialHandler;
    private final CCRRequestHandler<CCRUpdateRequest, CCAUpdateResponse> ccrUpdateHandler;
    private final CCRRequestHandler<CCRTerminateRequest, CCATerminateResponse> ccrTerminateHandler;
    private final CCRRequestHandler<CCRSmsRequest, CCASmsResponse> ccrSmsHandler;
    private final CCRRequestHandler<CCRSmsRefundRequest, CCASmsRefundResponse> ccrSmsRefundHandler;

    @Override
    public void processCCRInitial(CCRInitialRequest request, StreamObserver<CCAInitialResponse> responseObserver) {
        CCAInitialResponse response = ccrInitialHandler.handle(request);
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void processCCRUpdate(CCRUpdateRequest request, StreamObserver<CCAUpdateResponse> responseObserver) {
        CCAUpdateResponse response = ccrUpdateHandler.handle(request);
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void processCCRTerminate(CCRTerminateRequest request, StreamObserver<CCATerminateResponse> responseObserver) {
        CCATerminateResponse response = ccrTerminateHandler.handle(request);
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void processCCRSms(CCRSmsRequest request, StreamObserver<CCASmsResponse> responseObserver) {
        CCASmsResponse response = ccrSmsHandler.handle(request);
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void processCCRSmsRefund(CCRSmsRefundRequest request, StreamObserver<CCASmsRefundResponse> responseObserver) {
        CCASmsRefundResponse response = ccrSmsRefundHandler.handle(request);
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }
}
