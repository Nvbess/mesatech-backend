package cl.mesatech.ms_solicitudes.controller;

import java.util.List;

import org.springframework.web.bind.annotation.*;

import cl.mesatech.ms_solicitudes.model.CategoriaLocal;
import cl.mesatech.ms_solicitudes.service.CategoriaLocalService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/categorias-locales")
@RequiredArgsConstructor
public class CategoriaLocalController {

    private final CategoriaLocalService categoriaLocalService;

    @GetMapping
    public List<CategoriaLocal> listar() {
        return categoriaLocalService.listar();
    }
}
