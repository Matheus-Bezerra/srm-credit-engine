package dev.matheus.creditengine.adapter.in.web.controller;

import java.util.List;

import org.springframework.web.bind.annotation.RestController;

import dev.matheus.creditengine.adapter.in.web.api.AssignorApi;
import dev.matheus.creditengine.adapter.in.web.dto.assignor.AssignorResponse;
import dev.matheus.creditengine.application.service.assignor.AssignorService;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
class AssignorController implements AssignorApi {

    private final AssignorService assignorService;

    @Override
    public List<AssignorResponse> list() {
        return assignorService.list().stream().map(AssignorResponse::from).toList();
    }
}
