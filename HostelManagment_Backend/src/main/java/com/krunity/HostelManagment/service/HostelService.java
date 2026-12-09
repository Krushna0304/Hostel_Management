package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.Mapper.HostelMapper;
import com.krunity.HostelManagment.util.ApplicationContext;

import org.springframework.transaction.annotation.Transactional;

import com.krunity.HostelManagment.dto.*;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.Hostel;
import com.krunity.HostelManagment.repository.HostelRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.List;

@Service
public class HostelService {

    private final HostelRepository hostelRepository;
    private final UserService userService;


    public HostelService(HostelRepository hostelRepository, UserService userService) {
        this.hostelRepository = hostelRepository;
        this.userService = userService;
    }

    public Hostel findByHostelIdAndOwnerUserId(UUID hostelId, UUID ownerUserId) {
        return hostelRepository.findById(hostelId)
                .filter(h -> h.getOwner().getUserId().equals(ownerUserId))
                .orElseThrow(() -> new NotFoundException("Hostel not found or you do not have access to it"));

    }
    public void createHostel(CreateHostelRequest createHostelRequest) {
        UUID ownerId = userService.getLoggedInUserId();

        if (hostelRepository.existsByHostelNameAndOwner_UserId(createHostelRequest.getHostelName(), ownerId)) {
            throw new com.krunity.HostelManagment.exception.AlreadyExistException("Hostel name already exists for this owner");
        }
        
        Hostel hostel = HostelMapper.toEntity(createHostelRequest);
        hostelRepository.save(hostel);
    }

    public void deleteHostel(String hostelId) {
        UUID uuid = UUID.fromString(hostelId);
        UUID userId = userService.getLoggedInUserId();

        long deletedCount = hostelRepository.deleteByHostelIdAndOwner_UserId(
                uuid,
                userId
        );
        if (deletedCount == 0) {throw new NotFoundException("Hostel not found or unauthorized");}
    }

    public Hostel getById(UUID hostelId) {
        return hostelRepository.findById(hostelId)
                .orElseThrow(() -> new IllegalArgumentException("Hostel not found"));
    }

    public HostelResponse updateHostel(String hostelId,CreateHostelRequest createHostelRequest) {

        UUID uuid = UUID.fromString(hostelId);
        UUID userId = userService.getLoggedInUserId();

        Hostel hostel = hostelRepository.findByHostelIdAndOwner_UserId(uuid,userId);
        
        if (hostel == null) {
            throw new NotFoundException("Hostel not found or unauthorized");
        }

        if (!hostel.getHostelName().equals(createHostelRequest.getHostelName())) {
            if (hostelRepository.existsByHostelNameAndOwner_UserId(createHostelRequest.getHostelName(), userId)) {
                throw new com.krunity.HostelManagment.exception.AlreadyExistException("Hostel name already exists for this owner");
            }
        }

        hostel.setHostelName(createHostelRequest.getHostelName());
        hostel.setHostelAddress(createHostelRequest.getHostelAddress());
        hostel.setOwner(ApplicationContext.getUser());

        hostelRepository.save(hostel);
        return HostelMapper.toDto(hostel);
    }

    public HostelResponse getMyHostelDetails(String hostelId) {
        UUID uuid = UUID.fromString(hostelId);
        UUID userId = userService.getLoggedInUserId();

        Hostel hostel = hostelRepository.findByHostelIdAndOwner_UserId(uuid,userId);
        if(hostel == null) {
            throw new NotFoundException("Hostel not found");
        }
        return HostelMapper.toDto(hostel);
    }
    
    @Transactional(readOnly = true)
    public List<HostelResponse> getAllHostelsForCurrentUser() {
        UUID userId =userService.getLoggedInUserId();

        return hostelRepository.findByOwner_UserId(userId).stream()
                .map(HostelMapper::toDto)
                .toList();
    }

}
