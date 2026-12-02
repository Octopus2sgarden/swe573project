package org.indigenouscrafts.platform.craft;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.indigenouscrafts.platform.craft.dto.CraftDetail;
import org.indigenouscrafts.platform.craft.dto.CraftSummary;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest;
import org.indigenouscrafts.platform.craft.dto.ImageResponse;
import org.indigenouscrafts.platform.craft.dto.MapMarker;
import org.indigenouscrafts.platform.craft.dto.MapRow;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest.DimensionInput;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest.LocationInput;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest.PartInput;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest.RegionInput;
import org.indigenouscrafts.platform.location.Location;
import org.indigenouscrafts.platform.location.LocationRepository;
import org.indigenouscrafts.platform.ontology.OntologyTerm;
import org.indigenouscrafts.platform.ontology.OntologyTerm.Vocabulary;
import org.indigenouscrafts.platform.ontology.OntologyTermRepository;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Creates (#32), lists and shows (#33), updates and removes (#34) and searches (#43) crafts. */
@Service
public class CraftService {

    // Dimensions measured in length units; WEIGHT uses the weight unit.
    private static final int MAX_PAGE_SIZE = 50;

    private static final Set<CraftDimension.Type> LENGTH_TYPES = EnumSet.of(
            CraftDimension.Type.WIDTH, CraftDimension.Type.HEIGHT,
            CraftDimension.Type.DEPTH, CraftDimension.Type.DIAMETER);

    private final CraftRepository craftRepository;
    private final OntologyTermRepository termRepository;
    private final TagRepository tagRepository;
    private final UserRepository userRepository;
    private final CraftImageRepository imageRepository;
    private final LocationRepository locationRepository;

    public CraftService(CraftRepository craftRepository, OntologyTermRepository termRepository,
                        TagRepository tagRepository, UserRepository userRepository,
                        CraftImageRepository imageRepository, LocationRepository locationRepository) {
        this.craftRepository = craftRepository;
        this.termRepository = termRepository;
        this.tagRepository = tagRepository;
        this.userRepository = userRepository;
        this.imageRepository = imageRepository;
        this.locationRepository = locationRepository;
    }

    /**
     * Saves a new craft for the logged-in user and returns its id.
     * The craft is published at once (FR-3.2): there is no approval step.
     * One transaction: if any rule fails, nothing is saved.
     */
    @Transactional
    public Long create(CreateCraftRequest request, Long userId) {
        // getReferenceById does not run a SELECT; it only needs the id for the foreign key.
        AppUser owner = userRepository.getReferenceById(userId);
        Craft craft = new Craft(owner, request.name().trim(), request.description().trim());
        craft.setStatus(Craft.Status.PUBLISHED);
        applyRequest(craft, request, userId);
        return craftRepository.save(craft).getId();
    }

    /**
     * Replaces all fields of a craft with the form's values (#34). The form always sends
     * the whole craft, so a field left empty is cleared. Only the owner may edit.
     * No save() call is needed: the craft is loaded in this transaction, so JPA writes
     * the changes to the database when the transaction ends ("dirty checking").
     */
    @Transactional
    public void update(Long id, CreateCraftRequest request, Long userId) {
        Craft craft = findPublished(id);
        if (!craft.isOwnedBy(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the person who added the craft can edit it.");
        }
        craft.setName(request.name().trim());
        craft.setDescription(request.description().trim());
        applyRequest(craft, request, userId);
    }

    /**
     * Removes a craft (#34): the owner, or an admin (moderation, FR-6).
     * Soft delete: the row stays with status REMOVED, so the change history (#57),
     * photos and links from other crafts keep working, and an admin could restore it.
     * Lists, the detail page and photo URLs only show PUBLISHED crafts, so for users it is gone.
     */
    @Transactional
    public void remove(Long id, Long userId, boolean admin) {
        Craft craft = findPublished(id);
        if (!admin && !craft.isOwnedBy(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the person who added the craft can remove it.");
        }
        craft.setStatus(Craft.Status.REMOVED);
    }

    // Used by create and update: everything except name, description, owner and status.
    private void applyRequest(Craft craft, CreateCraftRequest request, Long userId) {
        craft.setLocalName(trimToNull(request.localName()));
        craft.setAltNames(joinOrNull(request.altNames()));
        craft.setCulturalRelevance(trimToNull(request.culturalRelevance()));
        craft.setHistory(trimToNull(request.history()));
        craft.setHeritageRecognition(trimToNull(request.heritageRecognition()));
        craft.setDistinctiveFeatures(trimToNull(request.distinctiveFeatures()));
        craft.setTransmission(trimToNull(request.transmission()));
        craft.setDyeMaking(trimToNull(request.dyeMaking()));
        craft.setParent(resolveParent(craft, request.parentCraftId()));

        applySize(craft, request);
        craft.replaceSteps(trimAll(request.steps()));
        craft.replaceTerms(resolveTerms(request));
        craft.replaceTags(resolveTags(request.tags()));
        craft.replaceLocations(resolveLocations(request.locations(), userId));
        craft.replaceVideos(videos(request.videos()));
        craft.replaceParts(resolveParts(craft, request));
    }

    /**
     * "Kind of" must point to a published craft, and must not make a loop:
     * Ebru → Hatip ebrusu → Ebru would never end when the page walks up the chain.
     * A new craft (id null) cannot be anyone's parent yet, so only edits can make a loop.
     */
    private Craft resolveParent(Craft craft, Long parentId) {
        if (parentId == null) {
            return null;
        }
        Craft parent = craftRepository.findByIdAndStatus(parentId, Craft.Status.PUBLISHED)
                .orElseThrow(() -> new InvalidCraftException("parentCraftId", "Parent craft not found."));
        if (craft.getId() != null) {
            for (Craft c = parent; c != null; c = c.getParent()) {
                if (c.getId().equals(craft.getId())) {
                    throw new InvalidCraftException("parentCraftId", "A craft cannot be a kind of itself or of its own variant.");
                }
            }
        }
        return parent;
    }

    private Craft findPublished(Long id) {
        return craftRepository.findByIdAndStatus(id, Craft.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Craft not found."));
    }

    /**
     * Published crafts that match the search (#43), newest first or A–Z.
     * Size is limited so nobody can ask for 10,000 rows at once.
     */
    @Transactional(readOnly = true)
    public PageResponse<CraftSummary> list(CraftSearch search, int page, int size) {
        Sort sort = "name".equals(search.sort())
                ? Sort.by(Sort.Direction.ASC, "name")
                : Sort.by(Sort.Direction.DESC, "createdAt");
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), sort);
        return summaries(craftRepository.findAll(specification(search), pageRequest));
    }

    /**
     * A page of crafts as cards: the list, the search, favorites (#46) and the profile (#47).
     * Must run inside a transaction, because terms and author are loaded lazily.
     */
    public PageResponse<CraftSummary> summaries(Page<Craft> crafts) {
        // Cover photos of all crafts on this page with one query: craft id -> photo URL.
        Map<Long, String> covers = crafts.isEmpty() ? Map.of() : imageRepository
                .findCoversByCraftIds(crafts.getContent().stream().map(Craft::getId).toList()).stream()
                .collect(Collectors.toMap(i -> i.getCraft().getId(), i -> ImageResponse.urlOf(i.getId())));
        return PageResponse.of(crafts, c -> CraftSummary.from(c, covers.get(c.getId())));
    }

    /** Builds the WHERE part of the search from the parts the user filled in. */
    Specification<Craft> specification(CraftSearch search) {
        Specification<Craft> spec = CraftSpecifications.published();
        if (search.text() != null && !search.text().isBlank()) {
            String text = search.text().strip();
            spec = spec.and(CraftSpecifications.matchesText(text.length() > 100 ? text.substring(0, 100) : text));
        }
        List<List<Long>> termFilters = Stream.of(search.categoryIds(), search.materialIds(), search.techniqueIds(),
                        search.toolIds(), search.colorIds(), search.regionIds(), search.periodIds())
                .map(CraftService::orEmpty)
                .filter(ids -> !ids.isEmpty())
                .toList();
        if (!termFilters.isEmpty()) {
            Map<Long, List<Long>> children = childrenByParent();
            for (List<Long> ids : termFilters) {
                spec = spec.and(CraftSpecifications.hasAnyTerm(withDescendants(ids, children)));
            }
        }
        if (search.placeRole() != null) {
            spec = spec.and(CraftSpecifications.hasPlaceRole(search.placeRole()));
        }
        return spec;
    }

    // parent id -> ids of its direct children, from all ~300 terms (one small query).
    private Map<Long, List<Long>> childrenByParent() {
        Map<Long, List<Long>> children = new HashMap<>();
        for (OntologyTerm t : termRepository.findAll()) {
            if (t.getParent() != null) {
                children.computeIfAbsent(t.getParent().getId(), k -> new ArrayList<>()).add(t.getId());
            }
        }
        return children;
    }

    /**
     * The chosen terms plus everything below them in the tree: filtering by "Ceramics" also
     * finds crafts linked only to "Çini" (Ceramics › Tiles › Çini). Same for regions:
     * "Anatolia" finds crafts from Marmara.
     */
    static Set<Long> withDescendants(List<Long> ids, Map<Long, List<Long>> children) {
        Set<Long> result = new LinkedHashSet<>();
        List<Long> todo = new ArrayList<>(ids);
        while (!todo.isEmpty()) {
            Long id = todo.removeLast();
            if (result.add(id)) {        // add() is false for a term we saw already
                todo.addAll(children.getOrDefault(id, List.of()));
            }
        }
        return result;
    }

    /** All places of published crafts for the map page (#39), each with the craft's cover photo. */
    @Transactional(readOnly = true)
    public List<MapMarker> mapMarkers() {
        List<MapRow> rows = craftRepository.findMapRows(Craft.Status.PUBLISHED);
        List<Long> craftIds = rows.stream().map(MapRow::craftId).distinct().toList();
        Map<Long, String> covers = craftIds.isEmpty() ? Map.of() : imageRepository.findCoversByCraftIds(craftIds).stream()
                .collect(Collectors.toMap(i -> i.getCraft().getId(), i -> ImageResponse.urlOf(i.getId())));
        return rows.stream().map(r -> r.withCover(covers.get(r.craftId()))).toList();
    }

    /** One published craft with everything the detail page needs; 404 if missing or removed. */
    @Transactional(readOnly = true)
    public CraftDetail get(Long id) {
        Craft craft = findPublished(id);
        List<ImageResponse> images = imageRepository.findByCraftIdOrderBySortOrderAscIdAsc(id).stream()
                .map(ImageResponse::from)
                .toList();
        return CraftDetail.from(craft, images);
    }

    // ---- size ----------------------------------------------------------------

    private void applySize(Craft craft, CreateCraftRequest request) {
        craft.setShape(request.shape());
        craft.setLengthUnit(request.lengthUnit());
        craft.setWeightUnit(request.weightUnit());
        craft.setSizeNote(trimToNull(request.sizeNote()));

        List<CraftDimension> dimensions = checkedDimensions(request.dimensions(), request, "dimensions", "");
        craft.replaceDimensions(dimensions);
    }

    /**
     * The size rules, shared by the craft and its parts (V10): one row per type, a range must
     * not go backwards, and a number needs a unit. field/prefix only shape the error message.
     */
    private static List<CraftDimension> checkedDimensions(List<DimensionInput> inputs, CreateCraftRequest request,
                                                          String field, String prefix) {
        List<CraftDimension> dimensions = new ArrayList<>();
        Set<CraftDimension.Type> seen = EnumSet.noneOf(CraftDimension.Type.class);
        for (DimensionInput d : orEmpty(inputs)) {
            // The table's primary key is (craft_id, dimension): one row per type.
            if (!seen.add(d.type())) {
                throw new InvalidCraftException(field, prefix + d.type() + " is given twice.");
            }
            if (d.valueTo() != null && d.valueTo().compareTo(d.valueFrom()) < 0) {
                throw new InvalidCraftException(field, prefix + d.type() + ": the range end is smaller than the start.");
            }
            // A number without a unit means nothing ("30" — cm? inches?).
            if (LENGTH_TYPES.contains(d.type()) && request.lengthUnit() == null) {
                throw new InvalidCraftException("lengthUnit", "Choose a length unit for the dimensions.");
            }
            if (d.type() == CraftDimension.Type.WEIGHT && request.weightUnit() == null) {
                throw new InvalidCraftException("weightUnit", "Choose a weight unit for the weight.");
            }
            dimensions.add(new CraftDimension(d.type(), d.valueFrom(), d.valueTo()));
        }
        return dimensions;
    }

    // ---- parts (V10) ----------------------------------------------------------

    /**
     * Builds the craft's parts in the form's order. Materials and colors are loaded with one
     * query for all parts, and checked like the craft's own terms (a color id in materialIds
     * is rejected). On edit the old parts are replaced, the same as steps and videos.
     */
    private List<CraftPart> resolveParts(Craft craft, CreateCraftRequest request) {
        List<PartInput> inputs = orEmpty(request.parts());
        Set<Long> termIds = inputs.stream()
                .flatMap(p -> Stream.concat(orEmpty(p.materialIds()).stream(), orEmpty(p.colorIds()).stream()))
                .collect(Collectors.toSet());
        // No query at all when no part has terms (most crafts).
        Map<Long, OntologyTerm> termsById = termIds.isEmpty() ? Map.of() : termRepository.findAllById(termIds).stream()
                .collect(Collectors.toMap(OntologyTerm::getId, Function.identity()));

        List<CraftPart> parts = new ArrayList<>();
        for (PartInput in : inputs) {
            String prefix = "Part \"" + in.name().trim() + "\": ";
            List<OntologyTerm> terms = new ArrayList<>();
            for (Long id : new LinkedHashSet<>(orEmpty(in.materialIds()))) {
                terms.add(checkedTerm(id, Vocabulary.MATERIAL, "parts", termsById));
            }
            for (Long id : new LinkedHashSet<>(orEmpty(in.colorIds()))) {
                terms.add(checkedTerm(id, Vocabulary.COLOR, "parts", termsById));
            }
            parts.add(new CraftPart(craft, parts.size() + 1, in.name().trim(), trimToNull(in.note()),
                    checkedDimensions(in.dimensions(), request, "parts", prefix), terms));
        }
        return parts;
    }

    // ---- vocabulary terms ----------------------------------------------------

    private List<CraftTerm> resolveTerms(CreateCraftRequest request) {
        List<RegionInput> regions = orEmpty(request.regions());

        // Load every term the request mentions with ONE query instead of one per id.
        Set<Long> allIds = Stream.of(
                        orEmpty(request.categoryIds()), orEmpty(request.materialIds()),
                        orEmpty(request.techniqueIds()), orEmpty(request.toolIds()),
                        orEmpty(request.colorIds()), orEmpty(request.periodIds()),
                        regions.stream().map(RegionInput::termId).toList())
                .flatMap(List::stream)
                .collect(Collectors.toSet());
        Map<Long, OntologyTerm> termsById = termRepository.findAllById(allIds).stream()
                .collect(Collectors.toMap(OntologyTerm::getId, Function.identity()));

        List<CraftTerm> links = new ArrayList<>();
        addTerms(links, request.categoryIds(), Vocabulary.CATEGORY, "categoryIds", termsById);
        addTerms(links, request.materialIds(), Vocabulary.MATERIAL, "materialIds", termsById);
        addTerms(links, request.techniqueIds(), Vocabulary.TECHNIQUE, "techniqueIds", termsById);
        addTerms(links, request.toolIds(), Vocabulary.TOOL, "toolIds", termsById);
        addTerms(links, request.colorIds(), Vocabulary.COLOR, "colorIds", termsById);
        addTerms(links, request.periodIds(), Vocabulary.PERIOD, "periodIds", termsById);

        // Regions carry a role. The primary key is (craft_id, term_id), so a region
        // can be linked once; if it comes twice, the first role wins.
        Set<Long> regionIds = new HashSet<>();
        for (RegionInput region : regions) {
            OntologyTerm term = checkedTerm(region.termId(), Vocabulary.REGION, "regions", termsById);
            if (regionIds.add(term.getId())) {
                links.add(new CraftTerm(term, region.role()));
            }
        }
        return links;
    }

    private void addTerms(List<CraftTerm> links, List<Long> ids, Vocabulary vocabulary,
                          String field, Map<Long, OntologyTerm> termsById) {
        // LinkedHashSet: drops duplicate ids but keeps the user's order.
        for (Long id : new LinkedHashSet<>(orEmpty(ids))) {
            // role = null: only region links have a role.
            links.add(new CraftTerm(checkedTerm(id, vocabulary, field, termsById), null));
        }
    }

    // The wiki rule: a term linked as a category must really be a CATEGORY term, etc.
    private OntologyTerm checkedTerm(Long id, Vocabulary vocabulary, String field,
                                     Map<Long, OntologyTerm> termsById) {
        OntologyTerm term = termsById.get(id);
        if (term == null) {
            throw new InvalidCraftException(field, "Term " + id + " not found.");
        }
        if (term.getVocabulary() != vocabulary) {
            throw new InvalidCraftException(field, "Term " + id + " is not a " + vocabulary + " term.");
        }
        return term;
    }

    // ---- video links (#56) ----
    private static List<CraftVideo> videos(List<CreateCraftRequest.VideoInput> inputs) {
        List<CraftVideo> videos = new ArrayList<>();
        for (CreateCraftRequest.VideoInput in : orEmpty(inputs)) {
            videos.add(new CraftVideo(videos.size() + 1, in.url().strip(), trimToNull(in.title())));
        }
        return videos;
    }

    // ---- places on the map (#39) ----------------------------------------------

    /**
     * An existing place is reused by id (two crafts at the same museum share one marker);
     * otherwise a new place is saved. A new place that comes twice in one request (same name
     * and point, e.g. a workshop where you can watch AND buy) is saved once.
     * The same place with the same role is kept once: (craft, place, role) is the primary key.
     */
    private List<CraftLocation> resolveLocations(List<LocationInput> inputs, Long userId) {
        List<CraftLocation> links = new ArrayList<>();
        Map<String, Location> created = new HashMap<>();
        // Location has no equals(): two entries are "the same place" when they are the same object.
        // That works because JPA returns one object per id inside a transaction.
        Set<List<Object>> seen = new HashSet<>();
        for (LocationInput in : orEmpty(inputs)) {
            Location place;
            if (in.locationId() != null) {
                place = locationRepository.findById(in.locationId())
                        .orElseThrow(() -> new InvalidCraftException("locations", "Place " + in.locationId() + " not found."));
            } else {
                String key = in.name().trim() + "|" + in.latitude() + "|" + in.longitude();
                place = created.computeIfAbsent(key, k -> locationRepository.save(new Location(in.name().trim(),
                        trimToNull(in.country()), trimToNull(in.region()), in.latitude(), in.longitude(), userId)));
            }
            if (seen.add(List.of(place, in.role()))) {
                links.add(new CraftLocation(place, in.role(), trimToNull(in.note()), userId));
            }
        }
        return links;
    }

    // ---- tags ----------------------------------------------------------------

    /** Reuses existing tags and creates the missing ones ("Paper Art" and "paper art" are one tag). */
    private List<Tag> resolveTags(List<String> names) {
        Set<String> normalized = new LinkedHashSet<>();
        for (String name : orEmpty(names)) {
            normalized.add(Tag.normalize(name));
        }
        List<Tag> tags = new ArrayList<>();
        for (String name : normalized) {
            tags.add(tagRepository.findByName(name).orElseGet(() -> tagRepository.save(new Tag(name))));
        }
        return tags;
    }

    // ---- small helpers -------------------------------------------------------

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }

    private static List<String> trimAll(List<String> texts) {
        return orEmpty(texts).stream().map(String::trim).toList();
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    // Stored like alt labels of terms: one text, separated by "; ".
    private static String joinOrNull(List<String> names) {
        List<String> trimmed = trimAll(names);
        return trimmed.isEmpty() ? null : String.join("; ", trimmed);
    }
}