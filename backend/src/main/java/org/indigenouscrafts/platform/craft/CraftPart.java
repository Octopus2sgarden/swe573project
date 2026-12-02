package org.indigenouscrafts.platform.craft;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.indigenouscrafts.platform.ontology.OntologyTerm;

/**
 * A part of a craft (table {@code craft_part}, V10), e.g. the body of a bağlama.
 *
 * <p>Why an entity and not an element collection like the steps? A part has its own
 * collections (dimensions, terms), and JPA cannot put a collection inside an embeddable
 * that is itself in a collection. So a part gets an id; it is still saved and deleted
 * together with its craft (cascade + orphanRemoval in {@link Craft}).
 */
@Entity
@Table(name = "craft_part")
public class CraftPart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "craft_id", nullable = false, updatable = false)
    private Craft craft;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(columnDefinition = "text")
    private String note;

    // Reuses the craft's dimension class: same columns, another table.
    @ElementCollection
    @CollectionTable(name = "craft_part_dimension", joinColumns = @JoinColumn(name = "part_id"))
    private List<CraftDimension> dimensions = new ArrayList<>();

    // Materials and colors. Terms are shared, so this is a real many-to-many.
    @ManyToMany
    @JoinTable(name = "craft_part_term",
            joinColumns = @JoinColumn(name = "part_id"),
            inverseJoinColumns = @JoinColumn(name = "term_id"))
    private List<OntologyTerm> terms = new ArrayList<>();

    /** Required by JPA. */
    protected CraftPart() {
    }

    public CraftPart(Craft craft, int sortOrder, String name, String note,
                     List<CraftDimension> dimensions, List<OntologyTerm> terms) {
        this.craft = craft;
        this.sortOrder = sortOrder;
        this.name = name;
        this.note = note;
        this.dimensions.addAll(dimensions);
        this.terms.addAll(terms);
    }

    public Long getId() { return id; }
    public Craft getCraft() { return craft; }
    public int getSortOrder() { return sortOrder; }
    public String getName() { return name; }
    public String getNote() { return note; }
    public List<CraftDimension> getDimensions() { return dimensions; }
    public List<OntologyTerm> getTerms() { return terms; }
}
