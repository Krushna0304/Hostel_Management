package com.krunity.HostelManagment.controller;

import com.krunity.HostelManagment.dto.CreateFloorRequest;
import com.krunity.HostelManagment.dto.FloorResponse;
import com.krunity.HostelManagment.service.FloorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/hostels/{hostelId}/floors")
public class FloorController {

    //Curd operations for Floors and Rooms can be added here
    private final FloorService floorService;

    //Add Floor to Hostel
    @PostMapping
    public ResponseEntity<Void> addFloorToHostel(@PathVariable String hostelId,@RequestBody @Valid CreateFloorRequest createFloorRequest) {
            floorService.createFloor(hostelId,createFloorRequest);
            return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/{floorId}")
    public ResponseEntity<FloorResponse> getFloorToHostel(@PathVariable String hostelId,@PathVariable String floorId) {
            FloorResponse floorResponse = floorService.getFloor(hostelId,floorId);
            return ResponseEntity.ok(floorResponse);
    }

    @PutMapping("/{floorId}")
    public ResponseEntity<FloorResponse> updateFloorToHostel(@PathVariable String hostelId,@PathVariable String floorId,@RequestBody @Valid CreateFloorRequest createFloorRequest) {
            FloorResponse floorResponse = floorService.updateFloor(floorId,createFloorRequest);
            return ResponseEntity.ok(floorResponse );
    }

    @DeleteMapping("/{floorId}")
    public ResponseEntity<Void> deleteFloorFromHostel(@PathVariable String hostelId,@PathVariable String floorId) {
            floorService.deleteFloor(floorId);
            return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @GetMapping
    public ResponseEntity<List<FloorResponse>> getAllFloorsInHostel(@PathVariable String hostelId) {
            List<FloorResponse> floors = floorService.getAllFloorsInHostel(hostelId);
            return ResponseEntity.ok(floors);
    }
}
