package tn.health.orchestrator.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Client SOAP minimal : construit l'enveloppe XML et lit les champs de la réponse. */
@Component
public class SoapClient {

    private static final String NS = "http://enicarthage.tn/health/patientrecord";
    private final RestClient rest;

    public SoapClient(@Value("${services.soap-url}") String baseUrl,
                      @Value("${internal.service-key}") String internalKey,
                      @Value("${soap.api-key}") String soapApiKey) {
        this.rest = RestClient.builder().baseUrl(baseUrl)
                .defaultHeader("X-Internal-Key", internalKey)
                .defaultHeader("X-Api-Key", soapApiKey)
                .build();
    }

    public Map<String, String> call(String operation, Map<String, String> params) {
        StringBuilder xml = new StringBuilder()
                .append("<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\" xmlns:hc=\"").append(NS).append("\">")
                .append("<soapenv:Body><hc:").append(operation).append("Request>");
        params.forEach((k, v) -> xml.append("<hc:").append(k).append('>').append(escape(v)).append("</hc:").append(k).append('>'));
        xml.append("</hc:").append(operation).append("Request></soapenv:Body></soapenv:Envelope>");

        String response = rest.post().uri("/ws")
                .contentType(MediaType.TEXT_XML)
                .body(xml.toString())
                .retrieve()
                .body(String.class);
        return parse(response);
    }

    private static Map<String, String> parse(String xml) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            var doc = f.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
            NodeList all = doc.getElementsByTagNameNS("*", "*");
            Map<String, String> out = new LinkedHashMap<>();
            for (int i = 0; i < all.getLength(); i++) {
                Element el = (Element) all.item(i);
                if (el.getLocalName().endsWith("Response")) {
                    NodeList children = el.getChildNodes();
                    for (int j = 0; j < children.getLength(); j++) {
                        Node n = children.item(j);
                        if (n instanceof Element c) out.put(c.getLocalName(), c.getTextContent());
                    }
                    break;
                }
            }
            return out;
        } catch (Exception e) {
            throw new IllegalStateException("Réponse SOAP illisible", e);
        }
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
