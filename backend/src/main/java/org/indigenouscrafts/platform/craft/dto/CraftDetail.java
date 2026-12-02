package org.indigenouscrafts.platform.craft.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftDimension;
import org.indigenouscrafts.platform.craft.CraftLocation;
import org.indigenouscrafts.platform.craft.CraftPart;
import org.indigenouscrafts.platform.craft.CraftTerm;
import org.indigenouscrafts.platform.craft.CraftTerm.RegionRole;
import org.indigenouscrafts.platform.craft.ProductionStep;
import org.indigenouscrafts.platform.craft.Tag;
import org.indigenouscrafts.platform.ontology.OntologyTerm;
import org.indigenouscrafts.platform.ontology.OntologyTerm.Vocabulary;

/**
 * Everything the detail page shows (#33). Terms are grouped by vocabulary,
 * so the page can show "Materials: …", "Techniques: …" without sorting them itself.
 */
public record CraftDetail(
        Long id,
        String name,
        String localName,
        List<String> altNames,
        String description,
        String culturalRelevance,
        String history,
        String heritageRecognition,
        String distinctiveFeatures,
        String transmission,
        String dyeMaking,
        CraftRef parent,
        String author,
        Long authorId,
        Craft.Shape shape,
        Craft.LengthUnit lengthUnit,
        Craft.WeightUnit weightUnit,
        String sizeNote,
        List<Dimension> dimensions,
        List<String> steps,
        List<TermRef> categories,
        List<TermRef> materials,
        List<TermRef> techniques,
        List<TermRef> tools,
        List<TermRef> colors,
        List<TermRef> periods,
        List<TermRef> regions,
        List<String> tags,
        List<ImageResponse> images,
        List<Place> locations,
        List<Video> videos,
        List<Part> parts,
        Instant createdAt,
        Instant updatedAt) {

    /** A linked craft ("kind of"). */
    public record CraftRef(Long id, String name) {
    }

    /** A vocabulary term on the craft. colorHex only for colors, role only for regions. */
    public record TermRef(Long id, String slug, String label, String localName,
                          String colorHex, RegionRole role) {
    }

    /** A video link (#56); the page decides how to show it (player for YouTube/Vimeo, link otherwise). */
    public record Video(String url, String title) {
    }

    /** A place on the map with what you can do there (#39). */
    public record Place(Long id, String name, String country, String region,
                        double latitude, double longitude, CraftLocation.Role role, String note) {
    }

    /** A part of the craft (V10); its sizes use the craft's units. */
    public record Part(Long id, String name, String note, List<Dimension> dimensions,
                       List<TermRef> materials, List<TermRef> colors) {
    }

    public record Dimension(CraftDimension.Type type, BigDecimal valueFrom, BigDecimal valueTo) {
    }

    /** Must be called inside a transaction: it reads the lazy collections. */
    public static CraftDetail from(Craft craft, List<ImageResponse> images) {
        return new CraftDetail(
                craft.getId(),
                craft.getName(),
                craft.getLocalName(),
                split(craft.getAltNames()),
                craft.getDescription(),
                craft.getCulturalRelevance(),
                craft.getHistory(),
                craft.getHeritageRecognition(),
                craft.getDistinctiveFeatures(),
                craft.getTransmission(),
                craft.getDyeMaking(),
                // A removed parent is not linked: its page would say "not found".
                craft.getParent() == null || craft.getParent().getStatus() != Craft.Status.PUBLISHED ? null
                        : new CraftRef(craft.getParent().getId(), craft.getParent().getName()),
                craft.getCreatedBy().getUsername(),
                // The page compares it with the logged-in user to show "Edit" / "Remove" (#34).
                craft.getCreatedBy().getId(),
                craft.getShape(),
                craft.getLengthUnit(),
                craft.getWeightUnit(),
                craft.getSizeNote(),
                craft.getDimensions().stream()
                        .map(d -> new Dimension(d.getType(), d.getValueFrom(), d.getValueTo()))
                        .toList(),
                craft.getSteps().stream().map(ProductionStep::getText).toList(),
                terms(craft, Vocabulary.CATEGORY),
                terms(craft, Vocabulary.MATERIAL),
                terms(craft, Vocabulary.TECHNIQUE),
                terms(craft, Vocabulary.TOOL),
                terms(craft, Vocabulary.COLOR),
                terms(craft, Vocabulary.PERIOD),
                terms(craft, Vocabulary.REGION),
                craft.getTags().stream().map(Tag::getName).toList(),
                images,
                craft.getLocations().stream()
                        .map(l -> new Place(l.getLocation().getId(), l.getLocation().getName(),
                                l.getLocation().getCountry(), l.getLocation().getRegion(),
                                l.getLocation().getLatitude(), l.getLocation().getLongitude(),
                                l.getRole(), l.getNote()))
                        .toList(),
                craft.getVideos().stream().map(v -> new Video(v.getUrl(), v.getTitle())).toList(),
                craft.getParts().stream().map(CraftDetail::toPart).toList(),
                craft.getCreatedAt(),
                craft.getUpdatedAt());
    }

    private static List<TermRef> terms(Craft craft, Vocabulary vocabulary) {
        return craft.getTerms().stream()
                .filter(link -> link.getTerm().getVocabulary() == vocabulary)
                .map(CraftDetail::toRef)
                .toList();
    }

    private static Part toPart(CraftPart p) {
        return new Part(p.getId(), p.getName(), p.getNote(),
                p.getDimensions().stream().map(d -> new Dimension(d.getType(), d.getValueFrom(), d.getValueTo())).toList(),
                partTerms(p, Vocabulary.MATERIAL),
                partTerms(p, Vocabulary.COLOR));
    }

    // A part's term has no region role, so role is always null here.
    private static List<TermRef> partTerms(CraftPart p, Vocabulary vocabulary) {
        return p.getTerms().stream()
                .filter(t -> t.getVocabulary() == vocabulary)
                .map(t -> new TermRef(t.getId(), t.getSlug(), t.getLabel(), t.getLocalName(), t.getColorHex(), null))
                .toList();
    }

    private static TermRef toRef(CraftTerm link) {
        OntologyTerm t = link.getTerm();
        return new TermRef(t.getId(), t.getSlug(), t.getLabel(), t.getLocalName(), t.getColorHex(), link.getRole());
    }

    // alt_names is stored as one text "a; b" (see CraftService).
    private static List<String> split(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.split(";")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
