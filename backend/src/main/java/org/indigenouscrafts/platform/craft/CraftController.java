package org.indigenouscrafts.platform.craft;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.indigenouscrafts.platform.craft.dto.CraftDetail;
import org.indigenouscrafts.platform.craft.dto.CraftSummary;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest;
import org.indigenouscrafts.platform.craft.dto.MapMarker;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/** REST endpoints for crafts: create (#32), list and detail (#33), update and delete (#34). */
@RestController
@RequestMapping("/api/crafts")
public class CraftController {

    private final CraftService craftService;

    public CraftController(CraftService craftService) {
        this.craftService = craftService;
    }

    /**
     * 201 Created, with the new craft's address in the Location header and its id
     * in the body. The form then opens the detail page (#33/#37) with this id.
     */
    @PostMapping
    public ResponseEntity<Map<String, Long>> create(@Valid @RequestBody CreateCraftRequest request,
                                                    @AuthenticationPrincipal Jwt jwt) {
        Long id = craftService.create(request, Long.valueOf(jwt.getSubject()));
        return ResponseEntity.created(URI.create("/api/crafts/" + id)).body(Map.of("id", id));
    }

    // Open to guests (SecurityConfig): anyone can browse, only logged-in users can add.
    @GetMapping
    public PageResponse<CraftSummary> list(@RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "12") int size) {
        return craftService.list(page, size);
    }

    // Map page (#39). Open to guests, like the list. /map is matched before /{id} because it is a fixed path.
    @GetMapping("/map")
    public List<MapMarker> map() {
        return craftService.mapMarkers();
    }

    @GetMapping("/{id}")
    public CraftDetail get(@PathVariable Long id) {
        return craftService.get(id);
    }

    /**
     * PUT = replace the whole craft with the form's values (the edit form sends every field).
     * 204 No Content: the page already has the data, it only needs to know it worked.
     */
    @PutMapping("/{id}")
    public ResponseEntity<Void> update(@PathVariable Long id, @Valid @RequestBody CreateCraftRequest request,
                                       @AuthenticationPrincipal Jwt jwt) {
        craftService.update(id, request, Long.valueOf(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

    // The role is in the token (TokenService), so no database query is needed to know if this is an admin.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        boolean admin = "ADMIN".equals(jwt.getClaimAsString("role"));
        craftService.remove(id, Long.valueOf(jwt.getSubject()), admin);
        return ResponseEntity.noContent().build();
    }
}
