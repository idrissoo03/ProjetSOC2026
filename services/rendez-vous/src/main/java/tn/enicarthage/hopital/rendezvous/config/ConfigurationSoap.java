package tn.enicarthage.hopital.rendezvous.config;

import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.config.annotation.EnableWs;
import org.springframework.ws.transport.http.MessageDispatcherServlet;
import org.springframework.ws.wsdl.wsdl11.SimpleWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;

@EnableWs
@Configuration
public class ConfigurationSoap {
    @Bean
    ServletRegistrationBean<MessageDispatcherServlet> servletSoap(ApplicationContext contexte) {
        var servlet = new MessageDispatcherServlet();
        servlet.setApplicationContext(contexte);
        servlet.setTransformWsdlLocations(true);
        return new ServletRegistrationBean<>(servlet, "/ws", "/ws/*");
    }

    /** Publié sur /ws/rendezvous.wsdl */
    @Bean(name = "rendezvous")
    SimpleWsdl11Definition wsdl() {
        return new SimpleWsdl11Definition(new ClassPathResource("soap/rdv.wsdl"));
    }

    /** Publié sur /ws/rdv.xsd, importé par le WSDL */
    @Bean(name = "rdv")
    SimpleXsdSchema schema() {
        return new SimpleXsdSchema(new ClassPathResource("soap/rdv.xsd"));
    }
}
