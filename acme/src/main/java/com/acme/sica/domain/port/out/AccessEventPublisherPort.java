package com.acme.sica.domain.port.out;

import com.acme.sica.pattern.observer.AccesoEvento;
import com.acme.sica.pattern.observer.AccesoObserver;

/**
 * Puerto de publicación/suscripción de eventos de acceso en tiempo real.
 */
public interface AccessEventPublisherPort {

    void publicar(AccesoEvento evento);

    void suscribir(AccesoObserver observer);

    void cancelarSuscripcion(AccesoObserver observer);
}
