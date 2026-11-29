package com.acme.sica.infrastructure.adapter.out.persistence;

import com.acme.sica.domain.port.out.AccessEventPublisherPort;
import com.acme.sica.pattern.observer.AccesoEvento;
import com.acme.sica.pattern.observer.AccesoObserver;
import com.acme.sica.pattern.observer.AccesoSubject;

/**
 * Adaptador de eventos en memoria post-commit que implementa {@link AccessEventPublisherPort}.
 */
public final class AccesoEventBusAdapter implements AccessEventPublisherPort, AutoCloseable {
    private final AccesoSubject accesoSubject;

    public AccesoEventBusAdapter(AccesoSubject accesoSubject) {
        this.accesoSubject = accesoSubject;
    }

    @Override
    public void publicar(AccesoEvento evento) {
        accesoSubject.notificarObservadores(evento);
    }

    @Override
    public void suscribir(AccesoObserver observer) {
        accesoSubject.registrarObservador(observer);
    }

    @Override
    public void cancelarSuscripcion(AccesoObserver observer) {
        accesoSubject.removerObservador(observer);
    }

    public AccesoSubject delegate() {
        return accesoSubject;
    }

    @Override
    public void close() {
        accesoSubject.close();
    }
}
