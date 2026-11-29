package org.indigenouscrafts.platform.craft;

import java.util.Collection;

import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

/**
 * Pieces of the craft search query (#43). A Specification is one WHERE condition written in Java;
 * the service combines the pieces it needs with and(), so an empty filter adds nothing to the SQL.
 *
 * <p>Conditions on linked rows (terms, tags, places) use EXISTS subqueries instead of joins:
 * a craft with three matching materials must still appear once, not three times.
 */
final class CraftSpecifications {

    private CraftSpecifications() {
    }

    static Specification<Craft> published() {
        return (root, query, cb) -> cb.equal(root.get("status"), Craft.Status.PUBLISHED);
    }

    /** The craft is linked to at least one of these terms (any vocabulary). */
    static Specification<Craft> hasAnyTerm(Collection<Long> termIds) {
        return (root, query, cb) -> {
            Subquery<Long> sub = query.subquery(Long.class);
            Root<Craft> c = sub.from(Craft.class);
            Join<Craft, CraftTerm> link = c.join("terms");
            sub.select(c.get("id")).where(
                    cb.equal(c.get("id"), root.get("id")),
                    link.get("term").get("id").in(termIds));
            return cb.exists(sub);
        };
    }

    /** The craft has a place on the map with this role. */
    static Specification<Craft> hasPlaceRole(CraftLocation.Role role) {
        return (root, query, cb) -> {
            Subquery<Long> sub = query.subquery(Long.class);
            Root<Craft> c = sub.from(Craft.class);
            Join<Craft, CraftLocation> place = c.join("locations");
            sub.select(c.get("id")).where(
                    cb.equal(c.get("id"), root.get("id")),
                    cb.equal(place.get("role"), role));
            return cb.exists(sub);
        };
    }

    /**
     * The text appears in the craft's own fields, a tag or a linked term (label, local name,
     * other labels). Search for "cini" finds "İznik çinisi" and every craft linked to "Çini".
     * Both sides go through lower(unaccent(...)) in PostgreSQL (V8), so case and accents do not matter.
     */
    static Specification<Craft> matchesText(String text) {
        String pattern = "%" + escapeLike(text.trim()) + "%";
        return (root, query, cb) -> {
            Expression<String> p = normalized(cb, cb.literal(pattern));

            Subquery<Long> terms = query.subquery(Long.class);
            Root<Craft> c1 = terms.from(Craft.class);
            Join<Craft, CraftTerm> link = c1.join("terms");
            terms.select(c1.get("id")).where(
                    cb.equal(c1.get("id"), root.get("id")),
                    cb.or(like(cb, link.get("term").get("label"), p),
                          like(cb, link.get("term").get("localName"), p),
                          like(cb, link.get("term").get("altLabels"), p)));

            Subquery<Long> tags = query.subquery(Long.class);
            Root<Craft> c2 = tags.from(Craft.class);
            Join<Craft, Tag> tag = c2.join("tags");
            tags.select(c2.get("id")).where(
                    cb.equal(c2.get("id"), root.get("id")),
                    like(cb, tag.get("name"), p));

            return cb.or(
                    like(cb, root.get("name"), p),
                    like(cb, root.get("localName"), p),
                    like(cb, root.get("altNames"), p),
                    like(cb, root.get("description"), p),
                    cb.exists(terms),
                    cb.exists(tags));
        };
    }

    private static Predicate like(CriteriaBuilder cb, Expression<String> column, Expression<String> pattern) {
        return cb.like(normalized(cb, column), pattern, '\\');
    }

    // unaccent first, then lower: lower("İ") would give "i" plus a combining dot.
    private static Expression<String> normalized(CriteriaBuilder cb, Expression<String> value) {
        return cb.lower(cb.function("unaccent", String.class, value));
    }

    /** "50%" must search for the text "50%", not "50 followed by anything". */
    static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
