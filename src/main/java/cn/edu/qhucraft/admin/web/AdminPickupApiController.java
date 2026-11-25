package cn.edu.qhucraft.admin.web;

import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.common.ApiResponse;
import cn.edu.qhucraft.order.application.OrderDtos;
import cn.edu.qhucraft.pickup.application.PickupDtos;
import cn.edu.qhucraft.pickup.application.PickupService;
import org.springframework.beans.factory.ObjectProvider;
import cn.edu.qhucraft.order.application.OrderCommands;
import cn.edu.qhucraft.common.security.CurrentSession;
import cn.edu.qhucraft.common.DomainException;
import org.springframework.http.HttpStatus;
import java.util.concurrent.ConcurrentHashMap;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminPickupApiController {

    private final ObjectProvider<PickupService> services;
    private final ObjectProvider<OrderCommands> commands;
    private final ConcurrentHashMap<Long, Attempts> attempts = new ConcurrentHashMap<>();
    public AdminPickupApiController(ObjectProvider<PickupService> services, ObjectProvider<OrderCommands> commands) { this.services = services; this.commands=commands; }
    private static final class Attempts { volatile long start; int count; }
    private void limit(long actor) {
        long now=System.currentTimeMillis();
        Attempts a=attempts.computeIfAbsent(actor, ignored->new Attempts());
        synchronized(a) {
            if(now-a.start>=60000 || now<a.start) { a.start=now; a.count=0; }
            if(++a.count>10) throw new DomainException(HttpStatus.TOO_MANY_REQUESTS,"TOO_MANY_REQUESTS","核销尝试过多，请稍后再试");
        }
        if(attempts.size()>10000) attempts.entrySet().removeIf(e->now-e.getValue().start>60000);
    }
    private PickupService service() {
        PickupService service = services.getIfAvailable();
        if (service == null) throw new NotImplementedFeature("MZC", "自提数据库服务");
        return service;
    }

    @GetMapping("/pickup-points")
    public ApiResponse<List<PickupDtos.PointView>> listPoints() {
        return ApiResponse.ok(service().listPointsForAdmin());
    }

    @PostMapping("/pickup-points")
    public ApiResponse<PickupDtos.PointView> createPoint(@Valid @RequestBody PickupDtos.PointWrite write) {
        return ApiResponse.ok(service().createPoint(write));
    }

    @PutMapping("/pickup-points/{id}")
    public ApiResponse<PickupDtos.PointView> updatePoint(@PathVariable long id,
                                            @Valid @RequestBody PickupDtos.PointUpdate update) {
        return ApiResponse.ok(service().updatePoint(id, update));
    }

    @PostMapping("/pickup-points/{id}/slots")
    public ApiResponse<PickupDtos.SlotView> createSlot(@PathVariable long id,
                                          @Valid @RequestBody PickupDtos.SlotWrite write) {
        return ApiResponse.ok(service().createSlot(id, write));
    }

    @GetMapping("/pickup-points/{id}/slots")
    public ApiResponse<List<PickupDtos.SlotView>> listSlots(@PathVariable long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.ok(service().listSlotsForAdmin(id, date));
    }

    @PatchMapping("/pickup-slots/{id}")
    public ApiResponse<PickupDtos.SlotView> updateSlot(@PathVariable long id,
                                          @Valid @RequestBody PickupDtos.SlotUpdate update) {
        return ApiResponse.ok(service().updateSlot(id, update));
    }

    @PostMapping("/pickup/verify")
    public ApiResponse<OrderDtos.OrderView> verify(@Valid @RequestBody OrderDtos.VerifyPickupRequest request) {
        var command=commands.getIfAvailable();
        if(command==null) throw new NotImplementedFeature("Zhang", "订单命令");
        long actor=CurrentSession.require().id(); limit(actor);
        return ApiResponse.ok(command.verify(actor,request));
    }
}
