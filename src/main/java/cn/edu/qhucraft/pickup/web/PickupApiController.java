package cn.edu.qhucraft.pickup.web;

import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.pickup.application.PickupDtos;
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

    @GetMapping
    public ApiResponse<List<PickupDtos.PointView>> listPoints() {
        // TODO MZC: delegate to PickupService.listActivePoints() once implemented.
        throw new NotImplementedFeature("MZC", "自取点列表");
    }

    @GetMapping("/{id}/slots")
    public ApiResponse<List<PickupDtos.SlotView>> listSlots(@PathVariable long id,
                                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        // TODO MZC: delegate to PickupService.listAvailableSlots(id, date) once implemented.
        throw new NotImplementedFeature("MZC", "可预约时段列表");
    }
}
