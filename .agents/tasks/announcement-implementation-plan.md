# Implementation Plan: Announcement Feature

## Overview
Implement a complete Announcement feature for the hostel management Spring Boot application. The Announcement model already exists but is orphaned (no repository, service, or controllers). This plan implements the full stack: repository, DTOs, mapper, service, and controllers for both owner and tenant operations.

## Key Design Decisions

### 1. Tenant Hostel Lookup Approach
**Decision**: Use RoomAllotment → Room → Hostel chain to find tenant's current hostel.

**Rationale**: After examining RoomAllotmentRepository and Agreement model:
- RoomAllotment has `room` field with direct access to `Room` entity
- Room has `hostel` field with direct access to `Hostel` entity  
- Agreement (MongoDB) does NOT have a direct hostel reference - it only has roomId and ownerId
- RoomAllotment has `findByTenant_UserIdAndRoomAllotmentStatusIn()` to find active allotments
- This matches the pattern used in TenantDashboardService which traverses allotment.getRoom().getHostel()

**Implementation**: Query `findByTenant_UserIdAndRoomAllotmentStatusIn(tenantId, [ACTIVE, UPCOMING])`, take first allotment, traverse `allotment.getRoom().getHostel().getHostelId()` to get hostelId.

### 2. Repository Query Methods
**Decision**: Use Spring Data JPA method naming for simple queries.

**Methods needed**:
- `findByHostel_HostelIdOrderByCreatedAtDesc(UUID hostelId)` - for tenant retrieval
- `findByHostel_HostelIdAndHostel_Owner_UserIdOrderByCreatedAtDesc(UUID hostelId, UUID ownerId)` - for owner retrieval with ownership verification

### 3. Constructor Injection Pattern
**Decision**: Follow TenantDashboardService pattern with constructor injection.

**Rationale**: Project is moving away from @Autowired field injection (still seen in AdminHostelService) toward constructor injection. TenantDashboardService shows the current best practice.

### 4. Mapper Pattern
**Decision**: Static utility class in `Mapper` package (capital M), no Spring annotations.

**Rationale**: AgreementMapper demonstrates this pattern - plain class with static methods only, manually called by services.

---

## Implementation Steps

- [ ] **1. Create AnnouncementRepository**
      
      Create `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\repository\AnnouncementRepository.java`
      
      Extend `JpaRepository<Announcement, UUID>` with two query methods:
      - `List<Announcement> findByHostel_HostelIdOrderByCreatedAtDesc(UUID hostelId)`
      - `List<Announcement> findByHostel_HostelIdAndHostel_Owner_UserIdOrderByCreatedAtDesc(UUID hostelId, UUID ownerId)`
      
      Annotate with `@Repository`.
      
      **Files**: 
      - `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\repository\AnnouncementRepository.java`
      
      **Verify**: Run `./mvnw clean compile` (or `.\mvnw.cmd clean compile` on Windows) and confirm no compilation errors.

- [ ] **2. Create DTOs (CreateAnnouncementRequest and AnnouncementResponse)**
      
      Create `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\dto\CreateAnnouncementRequest.java` with fields:
      - `UUID hostelId` (@NotNull)
      - `String title` (@NotBlank, @Size(max=100))
      - `String message` (@NotBlank, @Size(max=500))
      Use Lombok `@Data`.
      
      Create `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\dto\AnnouncementResponse.java` with fields:
      - `UUID announcementId`
      - `UUID hostelId`
      - `String hostelName`
      - `String title`
      - `String message`
      - `String createdBy`
      - `LocalDateTime createdAt`
      Use Lombok `@Data`, `@Builder`, `@NoArgsConstructor`, `@AllArgsConstructor`.
      
      **Files**: 
      - `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\dto\CreateAnnouncementRequest.java`
      - `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\dto\AnnouncementResponse.java`
      
      **Verify**: Run `./mvnw clean compile` and confirm DTOs compile without errors and validation annotations are present.

- [ ] **3. Create AnnouncementMapper**
      
      Create `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\Mapper\AnnouncementMapper.java` (note capital M in Mapper package).
      
      Static utility class (NO Spring annotations like @Component or @Service) following AgreementMapper pattern.
      
      Add static method:
      ```java
      public static AnnouncementResponse toResponse(Announcement announcement)
      ```
      
      Maps all fields from Announcement entity to AnnouncementResponse, including `announcement.getHostel().getHostelName()` for hostelName field.
      
      **Files**: 
      - `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\Mapper\AnnouncementMapper.java`
      
      **Verify**: Run `./mvnw clean compile` and verify mapper compiles and has no Spring annotations.

- [ ] **4. Create AnnouncementService**
      
      Create `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\service\AnnouncementService.java`.
      
      Annotate with `@Service`. Use constructor injection for three dependencies:
      - `AnnouncementRepository`
      - `HostelRepository`
      - `RoomAllotmentRepository`
      
      Follow TenantDashboardService constructor injection pattern.
      
      Implement three methods:
      
      **4a. createAnnouncement(CreateAnnouncementRequest request, UUID ownerId)**
      - Verify hostel ownership: `hostelRepository.findByHostelIdAndOwner_UserId(request.getHostelId(), ownerId)`
      - Throw NotFoundException if hostel not found or not owned by this owner
      - Build Announcement entity: set hostel, title, message, createdBy (use ownerId.toString() or fetch User and use displayName)
      - Save via `announcementRepository.save()`
      - Return `AnnouncementMapper.toResponse(savedAnnouncement)`
      
      **4b. getAnnouncementsForOwner(UUID hostelId, UUID ownerId)**
      - Verify ownership: `hostelRepository.findByHostelIdAndOwner_UserId(hostelId, ownerId)`
      - Throw UnauthorizedException if verification fails
      - Fetch: `announcementRepository.findByHostel_HostelIdAndHostel_Owner_UserIdOrderByCreatedAtDesc(hostelId, ownerId)`
      - Map list to AnnouncementResponse using `AnnouncementMapper.toResponse()`
      
      **4c. getAnnouncementsForTenant(UUID tenantId)**
      - Find active allotment: `roomAllotmentRepository.findByTenant_UserIdAndRoomAllotmentStatusIn(tenantId, List.of(RoomAllotmentStatus.ACTIVE, RoomAllotmentStatus.UPCOMING))`
      - If empty list, return empty list (tenant has no active allotment)
      - Otherwise: take first allotment, traverse `allotment.getRoom().getHostel().getHostelId()`
      - Fetch: `announcementRepository.findByHostel_HostelIdOrderByCreatedAtDesc(hostelId)`
      - Map list to AnnouncementResponse
      
      **Files**: 
      - `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\service\AnnouncementService.java`
      
      **Verify**: Run `./mvnw clean compile` and confirm service compiles with proper exception handling and constructor injection.

- [ ] **5. Create OwnerAnnouncementController**
      
      Create `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\controller\OwnerAnnouncementController.java`.
      
      Annotations: `@RestController`, `@RequestMapping("/owner/announcements")`, `@CrossOrigin(origins = "${app.cors.allowed-origins}", allowCredentials = "true")`, `@Slf4j`
      
      Use constructor injection for `AnnouncementService`.
      
      **Endpoints**:
      
      **5a. POST /owner/announcements**
      - Method: `createAnnouncement(@Valid @RequestBody CreateAnnouncementRequest request)`
      - Get current user: `User owner = ApplicationContext.getUser()`
      - Call: `announcementService.createAnnouncement(request, owner.getUserId())`
      - Wrap response in Map: `{ success: true, data: response, timestamp: LocalDateTime.now() }`
      - Error handling: NotFoundException → 404, other exceptions → 500
      - Follow AdminHostelController approve/suspend pattern
      
      **5b. GET /owner/announcements?hostelId=<uuid>**
      - Method: `getAnnouncementsForHostel(@RequestParam UUID hostelId)`
      - Get current user: `User owner = ApplicationContext.getUser()`
      - Call: `announcementService.getAnnouncementsForOwner(hostelId, owner.getUserId())`
      - Wrap response in Map: `{ success: true, data: list, timestamp: LocalDateTime.now() }`
      - Error handling: UnauthorizedException → 403, NotFoundException → 404, other → 500
      
      **Files**: 
      - `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\controller\OwnerAnnouncementController.java`
      
      **Verify**: Run `./mvnw clean compile` to ensure controller compiles without errors.

- [ ] **6. Add tenant endpoint to TenantController**
      
      Modify existing `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\controller\TenantController.java`.
      
      Add `AnnouncementService` to constructor parameters (constructor injection).
      
      Add new endpoint:
      
      **GET /tenant/announcements**
      - Method: `getAnnouncements()`
      - Get current user: `User tenant = ApplicationContext.getUser()`
      - Call: `announcementService.getAnnouncementsForTenant(tenant.getUserId())`
      - Return: `ResponseEntity.ok(response)` directly (following existing getDashboard pattern)
      - Error handling: consistent with other tenant endpoints
      
      **Files**: 
      - `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\controller\TenantController.java`
      
      **Verify**: Run `./mvnw test` to ensure no existing tests are broken. Run `./mvnw clean compile` to confirm no compilation errors.

- [ ] **7. Integration testing and verification**
      
      Start PostgreSQL and MongoDB. Run the application with `./mvnw spring-boot:run` (or `.\mvnw.cmd spring-boot:run` on Windows).
      
      Test all endpoints using REST client or Postman:
      - POST /owner/announcements (with valid JWT token for owner)
      - GET /owner/announcements?hostelId=<uuid> (with valid JWT token for owner)
      - GET /tenant/announcements (with valid JWT token for tenant)
      
      Verify:
      - Owner can create announcements for their hostels only
      - Owner can view announcements for their hostels only
      - Tenant can view announcements for their current hostel
      - Tenant with no active allotment gets empty list
      - All endpoints require authentication (401 if no token)
      - Proper error responses for unauthorized access and not found cases
      
      **Files**: All previously created files
      
      **Verify**: All endpoints respond correctly with appropriate status codes and data. No errors in application logs.

---

## Edge Cases Handled

1. **Tenant with no active allotment**: Returns empty list from getAnnouncementsForTenant
2. **Tenant with multiple allotments**: Takes first active/upcoming allotment (typically only one active at a time per tenant)
3. **Owner accessing another owner's hostel**: Throws UnauthorizedException due to ownership check
4. **Non-existent hostel**: Throws NotFoundException in createAnnouncement
5. **Invalid request data**: Handled by Jakarta validation annotations (@NotNull, @NotBlank, @Size)

## Exact Package and Class Names

1. `com.krunity.HostelManagment.repository.AnnouncementRepository`
2. `com.krunity.HostelManagment.dto.CreateAnnouncementRequest`
3. `com.krunity.HostelManagment.dto.AnnouncementResponse`
4. `com.krunity.HostelManagment.Mapper.AnnouncementMapper` (note capital M)
5. `com.krunity.HostelManagment.service.AnnouncementService`
6. `com.krunity.HostelManagment.controller.OwnerAnnouncementController`
7. Modified: `com.krunity.HostelManagment.controller.TenantController`

## Dependencies

All dependencies already exist in pom.xml:
- Spring Boot Starter Data JPA
- Spring Boot Starter Web
- Spring Boot Starter Validation
- Spring Boot Starter Security
- Lombok
- PostgreSQL Driver

No new dependencies need to be added.
