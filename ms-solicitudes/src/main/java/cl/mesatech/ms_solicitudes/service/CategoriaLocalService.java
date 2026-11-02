package cl.mesatech.ms_solicitudes.service;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.mesatech.ms_solicitudes.dto.CategoriaCreadaMensaje;
import cl.mesatech.ms_solicitudes.model.CategoriaLocal;
import cl.mesatech.ms_solicitudes.repository.CategoriaLocalRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CategoriaLocalService {

    private final CategoriaLocalRepository categoriaLocalRepository;

    @Transactional
    public CategoriaLocal guardar(CategoriaCreadaMensaje mensaje) {
        return categoriaLocalRepository.save(CategoriaLocal.builder()
                .categoriaId(mensaje.categoriaId())
                .nombre(mensaje.nombre())
                .eventId(mensaje.eventId())
                .fechaEvento(mensaje.fechaEvento())
                .recibidaEn(Instant.now())
                .build());
    }

    public List<CategoriaLocal> listar() {
        return categoriaLocalRepository.findAll();
    }

    public boolean existe(Long categoriaId) {
        return categoriaId != null && categoriaLocalRepository.existsById(categoriaId);
    }
}
