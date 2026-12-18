package com.krunity.HostelManagment.service;

import com.krunity.HostelManagment.Mapper.ElectricityMapper;
import com.krunity.HostelManagment.dto.CreateElectricityAccountRequest;
import com.krunity.HostelManagment.dto.ElectricityAccountDto;
import com.krunity.HostelManagment.exception.ConflictException;
import com.krunity.HostelManagment.exception.NotFoundException;
import com.krunity.HostelManagment.model.ElectricityAccount;
import com.krunity.HostelManagment.model.Room;
import com.krunity.HostelManagment.repository.ElectricityAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

// Electricity Account Management
// CURD operations

@Service
@Slf4j
@RequiredArgsConstructor
public class ElectricityAccountService {

    private final UserService userService;
    private final ElectricityAccountRepository accountRepository;
    private final RoomService roomService;

    @Transactional
    public ElectricityAccountDto createElectricityAccount(CreateElectricityAccountRequest request) {
        UUID ownerId = userService.getLoggedInUserId();

        // Validate room exists and belongs to owner
        validateRoomExistAndBelongsToOwner(request.getRoomId(), ownerId);

        // Check if account already exists for this room
        if (accountRepository.existsByRoomIdAndIsActiveTrue(request.getRoomId())) {
            throw new ConflictException("Electricity account already exists for this room");
        }

        // Check if account number is unique
        checkUniqueAccountNumber(request.getAccountNumber());

        ElectricityAccount account = ElectricityAccount.builder()
                .roomId(request.getRoomId())
                .accountNumber(request.getAccountNumber())
                .ownerId(ownerId)
                .isActive(true)
                .build();

        account = accountRepository.save(account);
        Room room = roomService.findById(account.getRoomId());
        return ElectricityMapper.mapToAccountDto(account, room);
    }

    @Transactional
    public ElectricityAccountDto updateElectricityAccount(
            UUID accountId, CreateElectricityAccountRequest request) {

        UUID ownerId = userService.getLoggedInUserId();
        ElectricityAccount account = validateAndReturnElectricityAccountOwner(accountId, ownerId);

        if (!account.getRoomId().equals(request.getRoomId())) {
            throw new ConflictException("An electricity account cannot be reassigned to a different room");
        }

        checkUniqueAccountNumber(request.getAccountNumber());
        account.setAccountNumber(request.getAccountNumber());

        ElectricityAccount savedAccount = accountRepository.save(account);
        Room room = roomService.findById(account.getRoomId());
        return ElectricityMapper.mapToAccountDto(savedAccount, room);
    }

    @Transactional(readOnly = true)
    public List<ElectricityAccountDto> getOwnerElectricityAccounts() {
        UUID ownerId = userService.getLoggedInUserId();
        List<ElectricityAccount> accounts = accountRepository.findByOwnerIdWithRoomDetails(ownerId);
        return accounts.stream()
                .map(account -> ElectricityMapper.mapToAccountDto(account, account.getRoom()))
                .collect(Collectors.toList());
    }

    //local helper methods
    private void validateRoomExistAndBelongsToOwner(UUID roomId, UUID ownerId) {
        Room room = roomService.findById(roomId);
        if (!room.getHostel().getOwner().getUserId().equals(ownerId)) {
            throw new ConflictException("You can only create accounts for your own rooms");
        }
    }

    private void checkUniqueAccountNumber(String accountNumber) {
        if (accountRepository.existsByAccountNumberAndIsActiveTrue(accountNumber)) {
            throw new ConflictException("Account number already exists");
        }
    }

    //public helper methods
    public ElectricityAccount validateAndReturnElectricityAccountOwner(UUID accId,UUID ownerId) {
        ElectricityAccount account = accountRepository.findById(accId)
                .orElseThrow(() -> new NotFoundException("Electricity account not found"));

        if (!account.getOwnerId().equals(ownerId)) {
            throw new ConflictException("You can only create bills for your own accounts");
        }
        return account;
    }
}
