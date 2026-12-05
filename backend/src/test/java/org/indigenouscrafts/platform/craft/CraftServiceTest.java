package org.indigenouscrafts.platform.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.indigenouscrafts.platform.craft.CraftTerm.RegionRole;
import org.indigenouscrafts.platform.craft.dto.CraftDetail;
import org.indigenouscrafts.platform.craft.dto.CraftSummary;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest.DimensionInput;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest.RegionInput;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest.LocationInput;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest.PartInput;
import org.indigenouscrafts.platform.craft.dto.MapMarker;
import org.indigenouscrafts.platform.craft.dto.MapRow;
import org.indigenouscrafts.platform.location.Location;
import org.indigenouscrafts.platform.location.LocationRepository;
import org.indigenouscrafts.platform.ontology.OntologyTerm;
import org.indigenouscrafts.platform.ontology.OntologyTerm.Vocabulary;
import org.indigenouscrafts.platform.ontology.OntologyTermRepository;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class CraftServiceTest {

    @Mock private CraftRepository craftRepository;
    @Mock private OntologyTermRepository termRepository;
    @Mock private TagRepository tagRepository;
    @Mock private UserRepository userRepository;
    @Mock private CraftImageRepository imageRepository;
    @Mock private LocationRepository locationRepository;

    @InjectMocks
    private CraftService craftService;

    private final OntologyTerm paperMarbling = term(48L, Vocabulary.CATEGORY, "cat-paper-marbling");
    private final OntologyTerm oxGall = term(269L, Vocabulary.MATERIAL, "mat-ox-gall");
    private final OntologyTerm anatolia = term(200L, Vocabulary.REGION, "region-anatolia");
    private final OntologyTerm red = term(300L, Vocabulary.COLOR, "color-red");

    // lenient: the list/get tests do not need the owner, and Mockito would
    // otherwise complain about an unused stub.
    @BeforeEach
    void ownerExists() {
        lenient().when(userRepository.getReferenceById(42L)).thenReturn(AppUser.local("seda", "seda@example.com", "hash"));
    }

    @Test
    void create_savesCraftWithStepsTermsAndTags() {
        when(termRepository.findAllById(anyIterable())).thenReturn(List.of(paperMarbling, oxGall, anatolia));
        Tag existing = new Tag("paper art");
        when(tagRepository.findByName("paper art")).thenReturn(Optional.of(existing));
        when(tagRepository.findByName("water")).thenReturn(Optional.empty());
        when(tagRepository.save(any(Tag.class))).thenAnswer(call -> call.getArgument(0));
        when(craftRepository.save(any(Craft.class))).thenAnswer(call -> {
            Craft c = call.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 7L);   // the database would set the id
            return c;
        });

        CreateCraftRequest request = request(
                List.of(48L, 48L),                                   // duplicate id is dropped
                List.of(269L),
                List.of(new RegionInput(200L, RegionRole.ORIGIN)),
                List.of(new DimensionInput(CraftDimension.Type.WIDTH, new BigDecimal("35"), new BigDecimal("50"))),
                Craft.LengthUnit.CM,
                List.of(" Paper Art ", "water", "PAPER ART"));       // "paper art" twice

        Long id = craftService.create(request, 42L);

        assertEquals(7L, id);
        ArgumentCaptor<Craft> saved = ArgumentCaptor.forClass(Craft.class);
        verify(craftRepository).save(saved.capture());
        Craft craft = saved.getValue();
        assertEquals("Ebru", craft.getName());                   // trimmed
        assertEquals(Craft.Status.PUBLISHED, craft.getStatus()); // FR-3.2: no approval
        assertEquals(List.of(1, 2), craft.getSteps().stream().map(ProductionStep::getStepNo).toList());
        // category + material + region = 3 links; the duplicate 48 is gone
        assertEquals(3, craft.getTerms().size());
        assertNull(craft.getTerms().get(0).getRole());
        assertEquals(RegionRole.ORIGIN, craft.getTerms().get(2).getRole());
        // two tags: the existing one is reused, "water" is new
        assertEquals(List.of("paper art", "water"), craft.getTags().stream().map(Tag::getName).toList());
        assertEquals(existing, craft.getTags().get(0));
    }

    @Test
    void create_colorIdInCategories_throwsAndSavesNothing() {
        when(termRepository.findAllById(anyIterable())).thenReturn(List.of(red));
        CreateCraftRequest request = request(List.of(300L), null, null, null, null, null);

        InvalidCraftException ex = assertThrows(InvalidCraftException.class,
                () -> craftService.create(request, 42L));
        assertEquals("categoryIds", ex.getField());
        verify(craftRepository, never()).save(any());
    }

    @Test
    void create_unknownTermId_throws() {
        when(termRepository.findAllById(anyIterable())).thenReturn(List.of(paperMarbling));
        CreateCraftRequest request = request(List.of(48L), List.of(999L), null, null, null, null);

        InvalidCraftException ex = assertThrows(InvalidCraftException.class,
                () -> craftService.create(request, 42L));
        assertEquals("materialIds", ex.getField());
    }

    @Test
    void create_dimensionWithoutUnit_throws() {
        CreateCraftRequest request = request(List.of(48L), null, null,
                List.of(new DimensionInput(CraftDimension.Type.WIDTH, new BigDecimal("35"), null)),
                null, null);                                         // no length unit

        InvalidCraftException ex = assertThrows(InvalidCraftException.class,
                () -> craftService.create(request, 42L));
        assertEquals("lengthUnit", ex.getField());
        verify(craftRepository, never()).save(any());
    }

    // ---- list and detail (#33) -------------------------------------------------

    @Test
    void list_returnsCardsWithCategoryLabels() {
        Craft ebru = new Craft(AppUser.local("seda", "seda@example.com", "hash"), "Ebru", "x".repeat(300));
        ebru.replaceTerms(List.of(new CraftTerm(paperMarbling, null), new CraftTerm(oxGall, null)));
        when(craftRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(ebru)));

        PageResponse<CraftSummary> page = craftService.list(CraftSearch.none(), 0, 12);

        assertEquals(1, page.totalItems());
        CraftSummary card = page.items().get(0);
        assertEquals("Ebru", card.name());
        assertEquals(List.of("cat-paper-marbling"), card.categories());   // the material is not a category
        assertEquals(201, card.excerpt().length());                       // 200 characters + "…"
        assertEquals("seda", card.author());
    }

    // ---- search (#43) -----------------------------------------------------------

    @Test
    void list_sortByName_isAlphabetical_otherwiseNewestFirst() {
        when(craftRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);

        craftService.list(search("name"), 0, 500);
        craftService.list(search("newest"), -3, 12);

        verify(craftRepository, times(2)).findAll(any(Specification.class), pageable.capture());
        Pageable byName = pageable.getAllValues().get(0);
        assertEquals(Sort.by(Sort.Direction.ASC, "name"), byName.getSort());
        assertEquals(50, byName.getPageSize());                       // capped
        Pageable newest = pageable.getAllValues().get(1);
        assertEquals(Sort.by(Sort.Direction.DESC, "createdAt"), newest.getSort());
        assertEquals(0, newest.getPageNumber());                      // negative page -> 0
    }

    @Test
    void withDescendants_addsTheWholeSubtree_once() {
        // Ceramics(1) > Tiles(2) > Çini(3), Ceramics(1) > Pottery(4); Textiles(9) has no children
        Map<Long, List<Long>> children = Map.of(1L, List.of(2L, 4L), 2L, List.of(3L));

        assertEquals(Set.of(1L, 2L, 3L, 4L), CraftService.withDescendants(List.of(1L, 2L), children));
        assertEquals(Set.of(9L), CraftService.withDescendants(List.of(9L), children));
    }

    @Test
    void specification_onlyLoadsTheTermTreeWhenATermFilterIsUsed() {
        craftService.specification(new CraftSearch("cini", null, List.of(), null, null, null, null, null,
                CraftLocation.Role.BOUGHT, null));
        verify(termRepository, never()).findAll();

        craftService.specification(new CraftSearch(null, List.of(48L), null, null, null, null, null, null, null, null));
        verify(termRepository).findAll();
    }

    @Test
    void escapeLike_searchesForPercentAndUnderscoreLiterally() {
        assertEquals("50\\% wool\\_x", CraftSpecifications.escapeLike("50% wool_x"));
    }

    @Test
    void get_groupsTermsByVocabulary() {
        Craft ebru = new Craft(AppUser.local("seda", "seda@example.com", "hash"), "Ebru", "Marbled paper.");
        ebru.replaceTerms(List.of(new CraftTerm(paperMarbling, null), new CraftTerm(anatolia, RegionRole.ORIGIN)));
        when(craftRepository.findByIdAndStatus(1L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));

        CraftDetail detail = craftService.get(1L);

        assertEquals(1, detail.categories().size());
        assertEquals(RegionRole.ORIGIN, detail.regions().get(0).role());
        assertTrue(detail.materials().isEmpty());
    }

    @Test
    void get_missingOrRemovedCraft_is404() {
        when(craftRepository.findByIdAndStatus(99L, Craft.Status.PUBLISHED)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> craftService.get(99L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    // ---- update and remove (#34) ---------------------------------------------

    @Test
    void update_byOwner_replacesFields() {
        Craft ebru = craftOwnedBy(7L, 42L);
        ebru.setCulturalRelevance("old text");
        ebru.replaceTags(List.of(new Tag("old")));
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(termRepository.findAllById(anyIterable())).thenReturn(List.of(paperMarbling));
        when(tagRepository.findByName("new")).thenReturn(Optional.empty());
        when(tagRepository.save(any(Tag.class))).thenAnswer(call -> call.getArgument(0));

        craftService.update(7L, request(List.of(48L), null, null, null, null, List.of("new")), 42L);

        assertEquals("Ebru", ebru.getName());                       // trimmed
        assertNull(ebru.getCulturalRelevance());                     // empty in the form = cleared
        assertEquals(List.of("new"), ebru.getTags().stream().map(Tag::getName).toList());
        assertEquals(2, ebru.getSteps().size());
        verify(craftRepository, never()).save(any());                // dirty checking writes it
    }

    @Test
    void update_byAnotherUser_isForbiddenAndChangesNothing() {
        Craft ebru = craftOwnedBy(7L, 42L);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> craftService.update(7L, request(List.of(48L), null, null, null, null, null), 99L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("Old name", ebru.getName());
    }

    @Test
    void update_parentThatIsItsOwnVariant_isRejected() {
        Craft ebru = craftOwnedBy(7L, 42L);
        Craft hatip = craftOwnedBy(8L, 42L);
        hatip.setParent(ebru);                                       // Hatip ebrusu is a kind of Ebru
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(craftRepository.findByIdAndStatus(8L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(hatip));
        CreateCraftRequest base = request(List.of(48L), null, null, null, null, null);
        CreateCraftRequest loop = withParent(base, 8L);              // Ebru a kind of Hatip ebrusu?

        InvalidCraftException ex = assertThrows(InvalidCraftException.class,
                () -> craftService.update(7L, loop, 42L));
        assertEquals("parentCraftId", ex.getField());
    }

    @Test
    void remove_byOwner_marksRemoved() {
        Craft ebru = craftOwnedBy(7L, 42L);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));

        craftService.remove(7L, 42L, false);

        assertEquals(Craft.Status.REMOVED, ebru.getStatus());        // soft delete, the row stays
                verify(craftRepository, never()).delete(any(Craft.class));
    }

    @Test
    void remove_byAnotherUser_isForbidden_butAdminMayRemove() {
        Craft ebru = craftOwnedBy(7L, 42L);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> craftService.remove(7L, 99L, false));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertFalse(ebru.getStatus() == Craft.Status.REMOVED);

        craftService.remove(7L, 99L, true);                          // admin (moderation)
        assertEquals(Craft.Status.REMOVED, ebru.getStatus());
    }

    // ---- places on the map (#39) -----------------------------------------------

    @Test
    void update_savesNewPlace_reusesExistingOne_andDropsDuplicateRole() {
        Craft ebru = craftOwnedBy(7L, 42L);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(termRepository.findAllById(anyIterable())).thenReturn(List.of(paperMarbling));
        Location museum = new Location("Museum", "Türkiye", "Istanbul", 41.0, 28.9, 1L);
        ReflectionTestUtils.setField(museum, "id", 5L);
        when(locationRepository.findById(5L)).thenReturn(Optional.of(museum));
        when(locationRepository.save(any(Location.class))).thenAnswer(call -> {
            Location l = call.getArgument(0);
            ReflectionTestUtils.setField(l, "id", 6L);
            return l;
        });
        List<LocationInput> places = List.of(
                new LocationInput(5L, "Museum", null, null, 41.0, 28.9, CraftLocation.Role.EXHIBITED, null),
                new LocationInput(5L, "Museum", null, null, 41.0, 28.9, CraftLocation.Role.EXHIBITED, null), // twice
                new LocationInput(null, " Workshop ", "Türkiye", null, 38.4, 27.1, CraftLocation.Role.LEARNED, " Courses "));

        craftService.update(7L, withLocations(request(List.of(48L), null, null, null, null, null), places), 42L);

        assertEquals(2, ebru.getLocations().size());
        assertEquals(museum, ebru.getLocations().get(0).getLocation());          // reused, not copied
        CraftLocation workshop = ebru.getLocations().get(1);
        assertEquals("Workshop", workshop.getLocation().getName());               // trimmed
        assertEquals("Courses", workshop.getNote());
        assertEquals(42L, workshop.getLocation().getCreatedBy());
    }

    @Test
    void update_newPlaceWithTwoRoles_isSavedOnce() {
        Craft ebru = craftOwnedBy(7L, 42L);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(termRepository.findAllById(anyIterable())).thenReturn(List.of(paperMarbling));
        when(locationRepository.save(any(Location.class))).thenAnswer(call -> call.getArgument(0));
        List<LocationInput> places = List.of(
                new LocationInput(null, "Workshop", null, null, 38.4, 27.1, CraftLocation.Role.PRACTICED, null),
                new LocationInput(null, "Workshop", null, null, 38.4, 27.1, CraftLocation.Role.BOUGHT, null));

        craftService.update(7L, withLocations(request(List.of(48L), null, null, null, null, null), places), 42L);

        verify(locationRepository, times(1)).save(any(Location.class));
        assertEquals(2, ebru.getLocations().size());
        assertEquals(ebru.getLocations().get(0).getLocation(), ebru.getLocations().get(1).getLocation());
    }

    @Test
    void update_savesVideoLinksInOrder_trimmed() {
        Craft ebru = craftOwnedBy(7L, 42L);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(termRepository.findAllById(anyIterable())).thenReturn(List.of(paperMarbling));
        CreateCraftRequest base = request(List.of(48L), null, null, null, null, null);
        CreateCraftRequest withVideos = new CreateCraftRequest(base.name(), base.localName(), base.altNames(),
                base.description(), base.culturalRelevance(), base.history(), base.heritageRecognition(),
                base.distinctiveFeatures(), base.transmission(), base.dyeMaking(), base.parentCraftId(), base.shape(),
                base.lengthUnit(), base.weightUnit(), base.sizeNote(), base.dimensions(), base.steps(),
                base.categoryIds(), base.materialIds(), base.techniqueIds(), base.toolIds(), base.colorIds(),
                base.periodIds(), base.regions(), base.tags(), null, List.of(
                        new CreateCraftRequest.VideoInput(" https://youtu.be/abc ", " Hatip ebrusu "),
                        new CreateCraftRequest.VideoInput("https://vimeo.com/123", "")), null);

        craftService.update(7L, withVideos, 42L);

        assertEquals(2, ebru.getVideos().size());
        assertEquals("https://youtu.be/abc", ebru.getVideos().get(0).getUrl());
        assertEquals("Hatip ebrusu", ebru.getVideos().get(0).getTitle());
        assertEquals(2, ebru.getVideos().get(1).getSortOrder());
        assertNull(ebru.getVideos().get(1).getTitle());
    }

    @Test
    void update_unknownPlaceId_isRejected() {
        Craft ebru = craftOwnedBy(7L, 42L);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(termRepository.findAllById(anyIterable())).thenReturn(List.of(paperMarbling));
        when(locationRepository.findById(99L)).thenReturn(Optional.empty());
        List<LocationInput> places = List.of(
                new LocationInput(99L, "Gone", null, null, 0.0, 0.0, CraftLocation.Role.SEEN, null));

        InvalidCraftException ex = assertThrows(InvalidCraftException.class,
                () -> craftService.update(7L, withLocations(request(List.of(48L), null, null, null, null, null), places), 42L));
        assertEquals("locations", ex.getField());
    }

    @Test
    void mapMarkers_addCoverPhotos() {
        when(craftRepository.findMapRows(Craft.Status.PUBLISHED)).thenReturn(List.of(
                new MapRow(7L, "Ebru", 5L, "Museum", "Türkiye", 41.0, 28.9, CraftLocation.Role.EXHIBITED)));
        Craft ebru = craftOwnedBy(7L, 42L);
        CraftImage cover = new CraftImage(ebru, 42L, "crafts/7/a.jpg", "image/jpeg", 10, null, null, true, 1);
        ReflectionTestUtils.setField(cover, "id", 100L);
        when(imageRepository.findCoversByCraftIds(List.of(7L))).thenReturn(List.of(cover));

        List<MapMarker> markers = craftService.mapMarkers();

        assertEquals(1, markers.size());
        assertEquals("/api/images/100", markers.get(0).coverUrl());
        assertEquals(41.0, markers.get(0).latitude());
    }

    // ---- parts (V10) -----------------------------------------------------------

    @Test
    void update_savesPartsInOrder_withMaterialsColorsAndSize() {
        Craft ebru = craftOwnedBy(7L, 42L);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(termRepository.findAllById(anyIterable())).thenReturn(List.of(paperMarbling, oxGall, red));
        List<PartInput> parts = List.of(
                new PartInput(" Body ", " carved from one piece ",
                        List.of(new DimensionInput(CraftDimension.Type.WIDTH, new BigDecimal("30"), null)),
                        List.of(269L), List.of(300L)),
                new PartInput("Strings", null, null, null, null));

        craftService.update(7L, withParts(request(List.of(48L), null, null, null, Craft.LengthUnit.CM, null), parts), 42L);

        assertEquals(2, ebru.getParts().size());
        CraftPart body = ebru.getParts().get(0);
        assertEquals("Body", body.getName());
        assertEquals("carved from one piece", body.getNote());
        assertEquals(1, body.getSortOrder());
        assertEquals(List.of(oxGall, red), body.getTerms());
        assertEquals(1, body.getDimensions().size());
        assertEquals(2, ebru.getParts().get(1).getSortOrder());
        assertTrue(ebru.getParts().get(1).getTerms().isEmpty());
    }

    @Test
    void update_partWithColorAsMaterial_isRejected() {
        Craft ebru = craftOwnedBy(7L, 42L);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(termRepository.findAllById(anyIterable())).thenReturn(List.of(paperMarbling, red));
        List<PartInput> parts = List.of(new PartInput("Body", null, null, List.of(300L), null));

        InvalidCraftException ex = assertThrows(InvalidCraftException.class,
                () -> craftService.update(7L, withParts(request(List.of(48L), null, null, null, null, null), parts), 42L));
        assertEquals("parts", ex.getField());
    }

    @Test
    void update_partSizeWithoutUnit_isRejected() {
        Craft ebru = craftOwnedBy(7L, 42L);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(termRepository.findAllById(anyIterable())).thenReturn(List.of(paperMarbling));
        List<PartInput> parts = List.of(new PartInput("Neck",  null,
                List.of(new DimensionInput(CraftDimension.Type.HEIGHT, new BigDecimal("60"), null)), null, null));

        InvalidCraftException ex = assertThrows(InvalidCraftException.class,
                () -> craftService.update(7L, withParts(request(List.of(48L), null, null, null, null, null), parts), 42L));
        assertEquals("lengthUnit", ex.getField());
    }

    // ---- helpers -------------------------------------------------------------

    private static CraftSearch search(String sort) {
        return new CraftSearch(null, null, null, null, null, null, null, null, null, sort);
    }

    private static CreateCraftRequest withLocations(CreateCraftRequest r, List<LocationInput> locations) {
        return new CreateCraftRequest(r.name(), r.localName(), r.altNames(), r.description(),
                r.culturalRelevance(), r.history(), r.heritageRecognition(), r.distinctiveFeatures(),
                r.transmission(), r.dyeMaking(), r.parentCraftId(), r.shape(), r.lengthUnit(), r.weightUnit(),
                r.sizeNote(), r.dimensions(), r.steps(), r.categoryIds(), r.materialIds(), r.techniqueIds(),
                r.toolIds(), r.colorIds(), r.periodIds(), r.regions(), r.tags(), locations, r.videos(), r.parts());
    }

    /** A saved craft (with id) whose owner has the given user id. */
    private static Craft craftOwnedBy(Long craftId, Long ownerId) {
        AppUser owner = AppUser.local("seda", "seda@example.com", "hash");
        ReflectionTestUtils.setField(owner, "id", ownerId);
        Craft craft = new Craft(owner, "Old name", "Old description.");
        ReflectionTestUtils.setField(craft, "id", craftId);
        return craft;
    }

    private static CreateCraftRequest withParent(CreateCraftRequest r, Long parentId) {
        return new CreateCraftRequest(r.name(), r.localName(), r.altNames(), r.description(),
                r.culturalRelevance(), r.history(), r.heritageRecognition(), r.distinctiveFeatures(),
                r.transmission(), r.dyeMaking(), parentId, r.shape(), r.lengthUnit(), r.weightUnit(),
                r.sizeNote(), r.dimensions(), r.steps(), r.categoryIds(), r.materialIds(), r.techniqueIds(),
                r.toolIds(), r.colorIds(), r.periodIds(), r.regions(), r.tags(), r.locations(), r.videos(), r.parts());
    }

    /** An Ebru craft with two steps; the rest varies per test. */
    private static CreateCraftRequest request(List<Long> categoryIds, List<Long> materialIds,
                                              List<RegionInput> regions, List<DimensionInput> dimensions,
                                              Craft.LengthUnit lengthUnit, List<String> tags) {
        return new CreateCraftRequest(
                " Ebru ", "Ebru", List.of("paper marbling"),
                "Patterns made by floating paint on thickened water.",
                null, null, null, null, null, null, null,
                Craft.Shape.FLAT, lengthUnit, null, null, dimensions,
                List.of("Prepare the size from gum tragacanth.", "Sprinkle the paints."),
                categoryIds, materialIds, null, null, null, null, regions,
                tags, null, null, null);
    }

    private static CreateCraftRequest withParts(CreateCraftRequest r, List<PartInput> parts) {
        return new CreateCraftRequest(r.name(), r.localName(), r.altNames(), r.description(),
                r.culturalRelevance(), r.history(), r.heritageRecognition(), r.distinctiveFeatures(),
                r.transmission(), r.dyeMaking(), r.parentCraftId(), r.shape(), r.lengthUnit(), r.weightUnit(),
                r.sizeNote(), r.dimensions(), r.steps(), r.categoryIds(), r.materialIds(), r.techniqueIds(),
                r.toolIds(), r.colorIds(), r.periodIds(), r.regions(), r.tags(), r.locations(), r.videos(), parts);
    }

    private static OntologyTerm term(Long id, Vocabulary vocabulary, String slug) {
        OntologyTerm term = OntologyTerm.createdByUser(vocabulary, slug, slug, null, null,
                null, null, null, null, 1, null);
        ReflectionTestUtils.setField(term, "id", id);
        return term;
    }
}