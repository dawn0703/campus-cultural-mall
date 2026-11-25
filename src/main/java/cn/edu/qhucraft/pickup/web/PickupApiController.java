package cn.edu.qhucraft.pickup.web;

import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.pickup.application.PickupDtos;
import cn.edu.qhucraft.pickup.application.PickupService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/pickup-points")
public class PickupApiController {

    private final ObjectProvider<PickupService> services;
    public PickupApiController(ObjectProvider<PickupService> services) { this.services = services; }
    private PickupService service() {
        PickupService service = services.getIfAvailable();
        if (service == null) throw new NotImplementedFeature("MZC", "自提数据库服务");
        return service;
    }

    @GetMapping
    public ApiResponse<List<PickupDtos.PointView>> listPoints() {
        return ApiResponse.ok(service().listActivePoints());
    }

    @GetMapping("/{id}/slots")
    public ApiResponse<List<PickupDtos.SlotView>> listSlots(@PathVariable long id,
                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(service().listAvailableSlots(id, date));
    }
}
