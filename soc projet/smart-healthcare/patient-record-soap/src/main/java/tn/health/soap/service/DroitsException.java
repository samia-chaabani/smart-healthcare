package tn.health.soap.service;

import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;

/** Convertie automatiquement en SOAP Fault (faultcode Client). */
@SoapFault(faultCode = FaultCode.CLIENT)
public class DroitsException extends RuntimeException {
    public DroitsException(String message) {
        super(message);
    }
}
