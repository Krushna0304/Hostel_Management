package com.krunity.HostelManagment.Mapper;

import com.krunity.HostelManagment.dto.ElectricityAccountDto;
import com.krunity.HostelManagment.dto.ElectricityBillDto;
import com.krunity.HostelManagment.dto.ElectricityPaymentDto;
import com.krunity.HostelManagment.enums.BillStatus;
import com.krunity.HostelManagment.enums.PaymentStatus;
import com.krunity.HostelManagment.model.ElectricityAccount;
import com.krunity.HostelManagment.model.ElectricityBill;
import com.krunity.HostelManagment.model.ElectricityPayment;
import com.krunity.HostelManagment.model.Room;

import java.math.BigDecimal;
import java.time.Month;

public class ElectricityMapper {

    public static ElectricityBillDto mapToBillDto(ElectricityBill bill,Integer tenantCount) {
        return baseBillDto(bill)
                .tenantCount(tenantCount)
                .totalAmount(bill.getTotalAmount())
                .paidAmount(bill.getPaidAmount())
                .remainingAmount(bill.getRemainingAmount())
                .status(bill.getStatus())
                .build();
    }
    public static ElectricityBillDto mapShareToBillDto(ElectricityBill bill, ElectricityPayment share)
    {
        boolean paid = share.getStatus() == PaymentStatus.COMPLETED;
        return baseBillDto(bill)
                .tenantId(share.getTenantId())
                .totalAmount(share.getAmount())
                .paidAmount(paid ? share.getAmount() : BigDecimal.ZERO)
                .remainingAmount(paid ? BigDecimal.ZERO : share.getAmount())
                .status(paid ? BillStatus.COMPLETED : BillStatus.PENDING)
                .build();
    }

    /** Common bill fields shared by the owner and tenant views. */
    public static ElectricityBillDto.ElectricityBillDtoBuilder baseBillDto(ElectricityBill bill)
    {
        String billPeriod = Month.of(bill.getBillMonth()).name() + " " + bill.getBillYear();

        return ElectricityBillDto.builder()
                .billId(bill.getBillId())
                .accountId(bill.getAccountId())
                .accountNumber(bill.getElectricityAccount() != null ?
                        bill.getElectricityAccount().getAccountNumber() : "N/A")
                .roomId(bill.getRoomId())
                .roomNumber(bill.getRoom() != null ? bill.getRoom().getRoomNumber() : "N/A")
                .hostelId(bill.getRoom() != null && bill.getRoom().getHostel() != null ?
                        bill.getRoom().getHostel().getHostelId() : null)
                .hostelName(bill.getRoom() != null && bill.getRoom().getHostel() != null ?
                        bill.getRoom().getHostel().getHostelName() : "Unknown")
                .ownerId(bill.getOwnerId())
                .billMonth(bill.getBillMonth())
                .billYear(bill.getBillYear())
                .billPeriod(billPeriod)
                .dueDate(bill.getDueDate())
                .notes(bill.getNotes())
                .createdAt(bill.getCreatedAt())
                .updatedAt(bill.getUpdatedAt());
    }

    public static ElectricityPaymentDto mapToPaymentDto(ElectricityPayment payment)
    {
        return ElectricityPaymentDto.builder()
                .paymentId(payment.getPaymentId())
                .billId(payment.getBillId())
                .tenantId(payment.getTenantId())
                .tenantName(payment.getTenant() != null ? payment.getTenant().getDisplayName() : "N/A")
                .amount(payment.getAmount())
                .paymentMode(payment.getPaymentMode())
                .status(payment.getStatus())
                .paymentReference(payment.getPaymentReference())
                .razorpayOrderId(payment.getRazorpayOrderId())
                .razorpayPaymentId(payment.getRazorpayPaymentId())
                .notes(payment.getNotes())
                .createdAt(payment.getCreatedAt())
                .paidAt(payment.getPaidAt())
                .build();
    }


    public static ElectricityAccountDto mapToAccountDto(ElectricityAccount account, Room room) {
        return ElectricityAccountDto.builder()
                .accountId(account.getAccountId())
                .roomId(account.getRoomId())
                .roomNumber(room != null ? room.getRoomNumber() : "N/A")
                .hostelId(room != null && room.getHostel() != null ?
                        room.getHostel().getHostelId() : null)
                .hostelName(room != null && room.getHostel() != null ?
                        room.getHostel().getHostelName() : "Unknown")
                .accountNumber(account.getAccountNumber())
                .ownerId(account.getOwnerId())
                .isActive(account.getIsActive())
                .createdAt(account.getCreatedAt())
                .updatedAt(account.getUpdatedAt())
                .build();
    }

}
