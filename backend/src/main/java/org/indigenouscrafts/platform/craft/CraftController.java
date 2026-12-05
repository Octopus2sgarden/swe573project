package org.indigenouscrafts.platform.craft;

import org.indigenouscrafts.platform.activity.ActivityLog;
import org.indigenouscrafts.platform.activity.ActivityLogService;
import org.indigenouscrafts.platform.follow.FollowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.indigenouscrafts.platform.craft.dto.CraftDetail;
import org.indigenouscrafts.platform.craft.dto.CraftSummary;
import org.indigenouscrafts.platform.craft.dto.CreateCraftRequest;
import org.indigenouscrafts.platform.craft.dto.MapMarker;
import org.indigenouscrafts.platform.craft.dto.PageResponse;
import org.indigenouscrafts.platform.security.CurrentUserConverter;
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
    private final ActivityLogService activityLog;
    private final FollowService followService;

    public CraftController(CraftService craftService, FollowService followService, ActivityLogService activityLog) {
        this.activityLog = activityLog;
        this.followService = followService;
        this.craftService = craftService;
    }

    /**
     * 201 Created, with the new craft's address in the Location header and its id
     * in the body. The form then opens the detail page (#33/#37) with this id.
     */
    @Operation(summary = "Create a craft (login required)",
            description = "Only name, description and one category are required. Term ids come from "
                    + "GET /api/categories, /api/materials, /api/techniques, /api/colors, /api/regions ...",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
                    examples = @ExampleObject(value = """
                            {
                              "name": "Ebru (marbling)",
                              "localName": "Ebru",
                              "description": "Colours floated on thickened water are combed into patterns and taken onto paper.",
                              "categoryIds": [3],
                              "materialIds": [21, 24],
                              "steps": ["Prepare the size (kitre) bath", "Sprinkle the colours", "Lay the paper and lift it"],
                              "tags": ["paper", "istanbul"],
                              "locations": [{ "name": "Istanbul", "country": "Türkiye",
                                              "latitude": 41.01, "longitude": 28.97, "role": "PRACTICED" }],
                              "videos": [{ "url": "https://www.youtube.com/watch?v=XXXXXXXXXXX", "title": "Ebru demonstration" }]
                            }"""))),
            responses = {
                    @ApiResponse(responseCode = "201", description = "Created; Location header = /api/crafts/{id}",
                            content = @Content(examples = @ExampleObject(value = "{ \"id\": 57 }"))),
                    @ApiResponse(responseCode = "400", description = "Validation error, e.g. no category",
                            content = @Content(examples = @ExampleObject(value = """
                                    { "title": "Bad Request", "status": 400,
                                      "errors": { "categoryIds": "choose at least one category" } }"""))),
                    @ApiResponse(responseCode = "401", description = "Not logged in", content = @Content)})
    @PostMapping
    public ResponseEntity<Map<String, Long>> create(@Valid @RequestBody CreateCraftRequest request,
                                                    @AuthenticationPrincipal Jwt jwt) {
        Long id = craftService.create(request, Long.valueOf(jwt.getSubject()));
        followService.tellFollowersAboutNewCraft(id);   // #59: the author's followers get a notification
        activityLog.log(Long.valueOf(jwt.getSubject()), ActivityLog.Action.CRAFT_CREATED, "CRAFT", id);   // #64
        return ResponseEntity.created(URI.create("/api/crafts/" + id)).body(Map.of("id", id));
    }

    /**
     * List and search (#33, #43). Open to guests (SecurityConfig): anyone can browse.
     * Example: /api/crafts?q=cini&category=12&color=300&color=301&place=BOUGHT&sort=name
     * A filter given twice (color=300&color=301) means "either of them".
     */
    @Operation(summary = "List and search crafts (open to guests)",
            description = "q = text search (accent-insensitive). Term filters also match narrower terms. "
                    + "place = PRACTICED | SEEN | BOUGHT | LEARNED | EXHIBITED. sort = newest | name.",
            responses = @ApiResponse(responseCode = "200", content = @Content(examples = @ExampleObject(
                    summary = "GET /api/crafts?q=ebru&size=1", value = """
                            {
                              "items": [{
                                "id": 12, "name": "Hatip ebrusu", "localName": "Hatip ebrusu",
                                "excerpt": "A marbling style with small symmetrical motifs ...",
                                "categories": ["Paper arts"], "author": "theresa_b74",
                                "createdAt": "2026-11-28T17:42:10Z", "coverImageUrl": "/api/images/31"
                              }],
                              "page": 0, "size": 1, "totalItems": 3, "totalPages": 3
                            }"""))))
    @GetMapping
    public PageResponse<CraftSummary> list(@RequestParam(required = false) String q,
                                           @RequestParam(required = false) List<Long> category,
                                           @RequestParam(required = false) List<Long> material,
                                           @RequestParam(required = false) List<Long> technique,
                                           @RequestParam(required = false) List<Long> tool,
                                           @RequestParam(required = false) List<Long> color,
                                           @RequestParam(required = false) List<Long> region,
                                           @RequestParam(required = false) List<Long> period,
                                           @RequestParam(required = false) CraftLocation.Role place,
                                           @RequestParam(defaultValue = "newest") String sort,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "12") int size) {
        CraftSearch search = new CraftSearch(q, category, material, technique, tool, color, region, period, place, sort);
        return craftService.list(search, page, size);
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
        activityLog.log(Long.valueOf(jwt.getSubject()), ActivityLog.Action.CRAFT_UPDATED, "CRAFT", id);
        return ResponseEntity.noContent().build();
    }

    // Admin = role from the database (CurrentUserConverter), so a removed admin right takes effect at once.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        craftService.remove(id, Long.valueOf(jwt.getSubject()), CurrentUserConverter.isAdmin());
        activityLog.log(Long.valueOf(jwt.getSubject()), ActivityLog.Action.CRAFT_REMOVED, "CRAFT", id);
        return ResponseEntity.noContent().build();
    }
}
