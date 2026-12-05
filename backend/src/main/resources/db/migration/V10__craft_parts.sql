-- Parts of a craft (instructor feedback, 1 Dec 2026): e.g. a bağlama has a body, a neck
-- and strings; each part can have its own size, materials and colors.
-- Sizes use the craft's units (craft.length_unit / weight_unit), so one craft never mixes cm and inches.

CREATE TABLE craft_part (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    craft_id    BIGINT       NOT NULL REFERENCES craft (id) ON DELETE CASCADE,
    -- Order in the form (1, 2, 3 ...). No UNIQUE here: on edit, JPA inserts the new
    -- parts before it deletes the old ones, so two rows can briefly share a number.
    sort_order  INT          NOT NULL,
    name        VARCHAR(120) NOT NULL,
    note        TEXT,

    CONSTRAINT craft_part_sort_positive CHECK (sort_order > 0)
);
CREATE INDEX craft_part_craft_idx ON craft_part (craft_id, sort_order);

-- Same shape as craft_dimension: one row per measured dimension of a part.
CREATE TABLE craft_part_dimension (
    part_id     BIGINT        NOT NULL REFERENCES craft_part (id) ON DELETE CASCADE,
    dimension   VARCHAR(10)   NOT NULL,
    value_from  NUMERIC(10,2) NOT NULL,
    value_to    NUMERIC(10,2),

    PRIMARY KEY (part_id, dimension),
    CONSTRAINT craft_part_dimension_check    CHECK (dimension IN ('WIDTH', 'HEIGHT', 'DEPTH', 'DIAMETER', 'WEIGHT')),
    CONSTRAINT craft_part_dimension_positive CHECK (value_from >= 0),
    CONSTRAINT craft_part_dimension_range    CHECK (value_to IS NULL OR value_to >= value_from)
);

-- Materials and colors of a part, picked from the ontology (the backend checks the vocabulary).
CREATE TABLE craft_part_term (
    part_id  BIGINT NOT NULL REFERENCES craft_part (id) ON DELETE CASCADE,
    term_id  BIGINT NOT NULL REFERENCES ontology_term (id),

    PRIMARY KEY (part_id, term_id)
);
CREATE INDEX craft_part_term_term_idx ON craft_part_term (term_id);
