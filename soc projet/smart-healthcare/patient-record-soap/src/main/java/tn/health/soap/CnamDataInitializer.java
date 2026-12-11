package tn.health.soap;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import tn.health.soap.service.CnamService;

/** Charge les données de démonstration au démarrage (une seule fois grâce au test de présence). */
@Component
public class CnamDataInitializer implements CommandLineRunner {

    private final CnamService service;

    public CnamDataInitializer(CnamService service) {
        this.service = service;
    }

    @Override
    public void run(String... args) {
        service.initData();
    }
}
