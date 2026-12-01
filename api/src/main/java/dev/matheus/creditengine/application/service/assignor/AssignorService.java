package dev.matheus.creditengine.application.service.assignor;

import java.util.List;

import org.springframework.stereotype.Service;

import dev.matheus.creditengine.application.port.out.persistence.AssignorRepository;
import dev.matheus.creditengine.domain.assignor.Assignor;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AssignorService {

    private final AssignorRepository repository;

    public List<Assignor> list() {
        return repository.findAll();
    }
}
