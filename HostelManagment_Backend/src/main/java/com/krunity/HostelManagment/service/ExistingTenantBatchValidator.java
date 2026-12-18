package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.dto.ExistingTenantOnboardingRequest;
import com.krunity.HostelManagment.model.Hostel;
import com.krunity.HostelManagment.model.Room;
import com.krunity.HostelManagment.model.RoomAgreementPlan;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

@Service
public class ExistingTenantBatchValidator {

    private final RoomAvailabilityService roomAvailabilityService;
    private final UserService userService;

    public ExistingTenantBatchValidator(RoomAvailabilityService roomAvailabilityService, UserService userService) {
        this.roomAvailabilityService = roomAvailabilityService;
        this.userService = userService;
    }

    public Map<Integer, Room> validateExistingTenantBatch(ExistingTenantOnboardingRequest request, Hostel hostel, RoomAgreementPlan plan) {
        List<String> errors = new ArrayList<>();
        Map<Integer, Room> rooms = new HashMap<>();
        Map<UUID, Integer> requestedBeds = new HashMap<>();
        Set<String> phones = new HashSet<>();

        for (int i = 0; i < request.getTenants().size(); i++) {
            int rowNo = i + 1;
            ExistingTenantOnboardingRequest.TenantRow  tenantRow = request.getTenants().get(i);
            processRow(rowNo,errors,tenantRow,rooms,requestedBeds,phones,request,hostel,plan);
        }

        for (Map.Entry<UUID, Integer> entry : requestedBeds.entrySet()) {
            Room room = rooms.values().stream().filter(r -> r.getRoomId().equals(entry.getKey())).findFirst().orElseThrow();
            // Use the existing date-aware availability rule for every row. The batch count protects shared rooms.
            int lowestAvailable = Integer.MAX_VALUE;
            for (int i = 0; i < request.getTenants().size(); i++) if (entry.getKey().equals(rooms.get(i) == null ? null : rooms.get(i).getRoomId())) {
                ExistingTenantOnboardingRequest.TenantRow row = request.getTenants().get(i);
                lowestAvailable = Math.min(lowestAvailable, roomAvailabilityService.getAvailableBeds(room.getRoomId(), row.getStartDate(), row.getEndDate()));
            }
            if (lowestAvailable < entry.getValue()) errors.add("Room " + room.getRoomNumber() + ": not enough beds available for this batch.");
        }

        if (!errors.isEmpty()) throw new IllegalArgumentException(String.join(" ", errors));
        return rooms;
    }
    private String normalizePhone(String phone) {
        return phone == null ? "" : phone.replaceAll("\\D", "");
    }

    private void processRow(int rowNo,List<String> errors,ExistingTenantOnboardingRequest.TenantRow row,
    Map<Integer, Room> rooms,
    Map<UUID, Integer> requestedBeds,
    Set<String> phones,ExistingTenantOnboardingRequest request,Hostel hostel, RoomAgreementPlan plan){

        String phone = normalizePhone(row.getPhoneNumber());

        validateName(row,errors,rowNo);
        validatePhoneNumber(phone,phones,errors,rowNo);
        validateDuration(plan,row,errors,rowNo);

        UUID floorId = row.getFloorId() != null ? row.getFloorId() : request.getDefaultFloorId();
        List<Room> matching = roomAvailabilityService.findByHostelId(hostel.getHostelId()).stream()
                .filter(r -> Boolean.TRUE.equals(r.getIsActive()) && r.getRoomNumber().equalsIgnoreCase(row.getRoomNumber().trim()))
                .filter(r -> floorId == null || r.getFloor().getFloorId().equals(floorId)).toList();

        if (floorId == null && matching.size() > 1) {
            errors.add("Row " + rowNo + ": Room " + row.getRoomNumber() + " exists on multiple floors. Please select a floor.");
        }
        else if (matching.isEmpty()) {
            errors.add("Row " + rowNo + ": Room/floor combination does not exist in the selected hostel.");
        }
        else if (matching.size() > 1) {
            errors.add("Row " + rowNo + ": Room selection is ambiguous. Please select a floor.");
        }
        else {
            rooms.put(rowNo - 1, matching.get(0)); requestedBeds.merge(matching.get(0).getRoomId(), 1, Integer::sum);
        }
    }

    private void validateName(ExistingTenantOnboardingRequest.TenantRow row,List<String> errors,int rowNo) {
        if (row.getName() == null || row.getName().trim().isEmpty()){
            errors.add("Row " + rowNo + ": Name is required.");
        }
    }
    private void validatePhoneNumber(String phone,Set<String> phones,List<String> errors,int rowNo) {
        if (!phone.matches("^[0-9]{10,15}$")) {
            errors.add("Row " + rowNo + ": Phone number must contain 10 to 15 digits.");
        }
        else if (!phones.add(phone)) {
            errors.add("Row " + rowNo + ": Duplicate phone number in this batch.");
        }
        else if (userService.existsByPhoneNumber(phone)){
            errors.add("Row " + rowNo + ": Phone number already belongs to an existing tenant.");
        }
    }
    private void validateDuration(RoomAgreementPlan plan,ExistingTenantOnboardingRequest.TenantRow row,List<String> errors,int rowNo) {
        if (row.getStartDate() == null || row.getEndDate() == null || !row.getEndDate().isAfter(row.getStartDate()))
            errors.add("Row " + rowNo + ": End date must be after start date.");
        else if (plan.getDuration() != null) {
            int duration = "NOT_FIXED".equalsIgnoreCase(plan.getDuration().getDurationType())
                    ? (plan.getDuration().getMinimumStayMonths() == null ? 1 : plan.getDuration().getMinimumStayMonths())
                    : (plan.getDuration().getValue() == null ? 0 : plan.getDuration().getValue());
            LocalDate minimumEnd = "YEAR".equalsIgnoreCase(plan.getDuration().getUnit())
                    && !"NOT_FIXED".equalsIgnoreCase(plan.getDuration().getDurationType())
                    ? row.getStartDate().plusYears(duration) : row.getStartDate().plusMonths(duration);
            if (duration > 0 && row.getEndDate().isBefore(minimumEnd))
                errors.add("Row " + rowNo + ": End date must satisfy the selected plan duration.");
        }
    }
}
