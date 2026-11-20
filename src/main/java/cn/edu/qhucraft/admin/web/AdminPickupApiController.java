package cn.edu.qhucraft.admin.web;

import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.order.application.OrderDtos;
import cn.edu.qhucraft.pickup.application.PickupDtos;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminPickupApiController {

    @GetMapping("/pickup-points")
    public ApiResponse<List<PickupDtos.PointView>> listPoints() {
        // TODO MZC: delegate to PickupService.listPointsForAdmin(), including disabled points.
        throw new NotImplementedFeature("MZC", "后台自取点列表");
    }

    @PostMapping("/pickup-points")
    public ApiResponse<PickupDtos.PointView> createPoint(@Valid @RequestBody PickupDtos.PointWrite write) {
        // TODO MZC: delegate to PickupService.createPoint(write) once implemented.
        throw new NotImplementedFeature("MZC", "新建自取点");
    }

    @PutMapping("/pickup-points/{id}")
    public ApiResponse<PickupDtos.PointView> updatePoint(@PathVariable long id,
                                            @Valid @RequestBody PickupDtos.PointUpdate update) {
        // TODO MZC: delegate to PickupService.updatePoint(id, update) once implemented.
        throw new NotImplementedFeature("MZC", "更新自取点");
    }

    @PostMapping("/pickup-points/{id}/slots")
    public ApiResponse<PickupDtos.SlotView> createSlot(@PathVariable long id,
                                          @Valid @RequestBody PickupDtos.SlotWrite write) {
        // TODO MZC: delegate to PickupService.createSlot(id, write) once implemented.
        throw new NotImplementedFeature("MZC", "新建预约时段");
    }

    @PatchMapping("/pickup-slots/{id}")
    public ApiResponse<PickupDtos.SlotView> updateSlot(@PathVariable long id,
                                          @Valid @RequestBody PickupDtos.SlotUpdate update) {
        // TODO MZC: delegate to PickupService.updateSlot(id, update) once implemented.
        throw new NotImplementedFeature("MZC", "更新预约时段");
    }

    @PostMapping("/pickup/verify")
    public ApiResponse<OrderDtos.OrderView> verify(@Valid @RequestBody OrderDtos.VerifyPickupRequest request) {
        // TODO MZC: later delegate to Zhang OrderCommands.verify(actorId, request).
        //  Do NOT issue direct UPDATE mall_order here; ownership/state transitions belong to order module.
        throw new NotImplementedFeature("MZC", "核销取货码");
    }
}
