package com.quickfix.shared.web;

import com.quickfix.shared.application.RuntimeStatusService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
@Tag(name = "Platform Runtime", description = "Public non-sensitive runtime status and test-mode flags")
public class RuntimeStatusController {

    private final RuntimeStatusService runtimeStatusService;

    public RuntimeStatusController(RuntimeStatusService runtimeStatusService) {
        this.runtimeStatusService = runtimeStatusService;
    }

    @GetMapping("/runtime-status")
    @Operation(summary = "Read admin-configurable runtime flags including TEST MODE banner status")
    public RuntimeStatusDto getRuntimeStatus() {
        return runtimeStatusService.getRuntimeStatus();
    }
}
