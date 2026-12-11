package tn.health.soap;

import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.config.annotation.EnableWs;
import org.springframework.ws.transport.http.MessageDispatcherServlet;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;

/** Approche contract-first : le WSDL est généré depuis patient-record.xsd. */
@EnableWs
@Configuration
public class WebServiceConfig {

    public static final String NS = "http://enicarthage.tn/health/patientrecord";

    @Bean
    public ServletRegistrationBean<MessageDispatcherServlet> messageDispatcherServlet(ApplicationContext ctx) {
        MessageDispatcherServlet servlet = new MessageDispatcherServlet();
        servlet.setApplicationContext(ctx);
        servlet.setTransformWsdlLocations(true);
        return new ServletRegistrationBean<>(servlet, "/ws/*");
    }

    /** WSDL exposé sur /ws/patientRecord.wsdl */
    @Bean(name = "patientRecord")
    public DefaultWsdl11Definition patientRecordWsdl(XsdSchema patientRecordSchema) {
        DefaultWsdl11Definition wsdl = new DefaultWsdl11Definition();
        wsdl.setPortTypeName("PatientRecordPort");
        wsdl.setLocationUri("/ws");
        wsdl.setTargetNamespace(NS);
        wsdl.setSchema(patientRecordSchema);
        return wsdl;
    }

    @Bean
    public XsdSchema patientRecordSchema() {
        return new SimpleXsdSchema(new ClassPathResource("patient-record.xsd"));
    }
}
