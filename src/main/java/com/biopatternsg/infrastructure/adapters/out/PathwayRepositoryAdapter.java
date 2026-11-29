/*
 * Copyright © 2026 biopatternsg (biopatternsg@gmail.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.biopatternsg.infrastructure.adapters.out;

import com.biopatternsg.domain.model.BiologicalPathway;
import com.biopatternsg.domain.model.GroupedPathway;
import com.biopatternsg.domain.model.GroupedPathwaysQuery;
import com.biopatternsg.domain.model.PathwayFilterQuery;
import com.biopatternsg.domain.model.PathwayGraph;
import com.biopatternsg.domain.port.out.repositories.PathwayRepository;
import com.biopatternsg.domain.util.LogSanitizer;
import com.biopatternsg.infrastructure.mapper.GroupedPathwayMapper;
import com.biopatternsg.infrastructure.mapper.PathwayGraphMapper;
import com.biopatternsg.infrastructure.mapper.PathwayMapper;
import com.biopatternsg.infrastructure.mongo.GroupedPathwayCollection;
import com.biopatternsg.infrastructure.mongo.PathwayCollection;
import com.biopatternsg.infrastructure.mongo.PathwayGraphCollection;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import io.quarkus.mongodb.panache.PanacheMongoRepository;
import io.quarkus.mongodb.panache.PanacheQuery;
import io.quarkus.panache.common.Page;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class PathwayRepositoryAdapter implements PathwayRepository, PanacheMongoRepository<PathwayCollection> {

    private static final int BATCH_SIZE = 5000;
    private static final int GROUPED_BATCH_SIZE = 1000;

    @PostConstruct
    void initIndexes() {
        try {
            mongoCollection().createIndex(Indexes.ascending("pipelineId", "startObject", "endObject"));
            mongoCollection().createIndex(Indexes.ascending("pipelineId", "objects.name"));
            GroupedPathwayCollection.mongoCollection().createIndex(Indexes.ascending("pipelineId", "length"));
            GroupedPathwayCollection.mongoCollection().createIndex(Indexes.ascending("pipelineId", "startObject", "endObject"));
            GroupedPathwayCollection.mongoCollection().createIndex(Indexes.ascending("pipelineId", "objects.name"));
            GroupedPathwayCollection.mongoCollection().createIndex(Indexes.ascending("pipelineId", "favorite"));
            PathwayGraphCollection.mongoCollection().createIndex(
                    Indexes.ascending("pipelineId"),
                    new IndexOptions().unique(true)
            );
            log.info("MongoDB indexes successfully initialized for pathways, grouped_pathways, and pathway_graphs");
        } catch (Exception e) {
            log.warn("Could not create MongoDB indexes automatically: {}", LogSanitizer.sanitize(e.getMessage()));
        }
    }

    @Override
    public void savePathwaysBatch(List<BiologicalPathway> pathways) {
        if (pathways == null || pathways.isEmpty()) {
            return;
        }
        int total = pathways.size();
        int totalBatches = (total + BATCH_SIZE - 1) / BATCH_SIZE;
        int batchIndex = 0;

        for (int i = 0; i < total; i += BATCH_SIZE) {
            batchIndex++;
            int end = Math.min(i + BATCH_SIZE, total);
            List<PathwayCollection> batchEntities = new ArrayList<>(end - i);
            for (int j = i; j < end; j++) {
                batchEntities.add(PathwayMapper.modelToCollection(pathways.get(j)));
            }
            persist(batchEntities);
            log.info("[MONGO BATCH] Persisted batch {}/{} ({}/{} pathways)",
                    batchIndex, totalBatches, end, total);
        }
        log.info("Persisted {} total pathways into MongoDB in {} batches of up to {}",
                total, totalBatches, BATCH_SIZE);
    }

    @Override
    public void saveGroupedPathwaysBatch(List<GroupedPathway> groupedPathways) {
        if (groupedPathways == null || groupedPathways.isEmpty()) {
            return;
        }
        int total = groupedPathways.size();
        int totalBatches = (total + GROUPED_BATCH_SIZE - 1) / GROUPED_BATCH_SIZE;
        int batchIndex = 0;

        for (int i = 0; i < total; i += GROUPED_BATCH_SIZE) {
            batchIndex++;
            int end = Math.min(i + GROUPED_BATCH_SIZE, total);
            List<GroupedPathwayCollection> batchEntities = new ArrayList<>(end - i);
            for (int j = i; j < end; j++) {
                batchEntities.add(GroupedPathwayMapper.modelToCollection(groupedPathways.get(j)));
            }
            GroupedPathwayCollection.persist(batchEntities);
            log.info("[MONGO GROUPED BATCH] Persisted batch {}/{} ({}/{} grouped pathways)",
                    batchIndex, totalBatches, end, total);
        }
        log.info("Persisted {} total grouped pathways into MongoDB in {} batches of up to {}",
                total, totalBatches, GROUPED_BATCH_SIZE);
    }

    @Override
    public void savePathwayGraph(PathwayGraph graph) {
        if (graph == null) {
            return;
        }
        PathwayGraphCollection existing = PathwayGraphCollection.find("pipelineId", graph.getPipelineId()).firstResult();
        PathwayGraphCollection entity = PathwayGraphMapper.modelToCollection(graph);
        if (existing != null) {
            entity.id = existing.id;
            entity.update();
        } else {
            entity.persist();
        }
        log.info("Persisted consolidated pathway graph for pipelineId: {}", LogSanitizer.sanitize(graph.getPipelineId()));
    }

    @Override
    public Optional<PathwayGraph> findGraphByPipelineId(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return Optional.empty();
        }
        PathwayGraphCollection entity = PathwayGraphCollection.find("pipelineId", pipelineId).firstResult();
        return Optional.ofNullable(entity).map(PathwayGraphMapper::collectionToModel);
    }

    @Override
    public List<BiologicalPathway> findByPipelineId(PathwayFilterQuery filterQuery) {
        if (filterQuery == null || filterQuery.pipelineId() == null || filterQuery.pipelineId().isBlank()) {
            return List.of();
        }
        Document query = new Document("pipelineId", filterQuery.pipelineId());
        if (filterQuery.startObject() != null && !filterQuery.startObject().isBlank()) {
            query.append("startObject", filterQuery.startObject());
        }
        if (filterQuery.endObject() != null && !filterQuery.endObject().isBlank()) {
            query.append("endObject", filterQuery.endObject());
        }
        if (filterQuery.containsObject() != null && !filterQuery.containsObject().isBlank()) {
            query.append("objects.name", filterQuery.containsObject());
        }

        PanacheQuery<PathwayCollection> panacheQuery = find(query);
        if (filterQuery.page() >= 0 && filterQuery.size() > 0) {
            panacheQuery = panacheQuery.page(Page.of(filterQuery.page(), filterQuery.size()));
        }
        return panacheQuery.list().stream()
                .map(PathwayMapper::collectionToModel)
                .toList();
    }

    @Override
    public List<GroupedPathway> findGroupedByPipelineId(GroupedPathwaysQuery groupedQuery) {
        if (groupedQuery == null || groupedQuery.pipelineId() == null || groupedQuery.pipelineId().isBlank()) {
            return List.of();
        }
        Document query = buildGroupedQuery(groupedQuery);
        PanacheQuery<GroupedPathwayCollection> panacheQuery = GroupedPathwayCollection.find(query);
        if (groupedQuery.page() >= 0 && groupedQuery.size() > 0) {
            panacheQuery = panacheQuery.page(Page.of(groupedQuery.page(), groupedQuery.size()));
        }
        return panacheQuery.list().stream()
                .map(GroupedPathwayMapper::collectionToModel)
                .toList();
    }

    @Override
    public long countGroupedByPipelineId(GroupedPathwaysQuery groupedQuery) {
        if (groupedQuery == null || groupedQuery.pipelineId() == null || groupedQuery.pipelineId().isBlank()) {
            return 0L;
        }
        Document query = buildGroupedQuery(groupedQuery);
        return GroupedPathwayCollection.count(query);
    }

    @Override
    public List<Integer> findDistinctGroupedLengthsByPipelineId(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return List.of();
        }
        try {
            List<Integer> lengths = new ArrayList<>();
            GroupedPathwayCollection.mongoCollection()
                    .distinct("length", new Document("pipelineId", pipelineId), Integer.class)
                    .into(lengths);
            lengths.sort(Integer::compareTo);
            return lengths;
        } catch (Exception e) {
            log.warn("Could not query distinct grouped pathway lengths for pipelineId {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            return List.of();
        }
    }

    @Override
    public List<String> findDistinctGroupedStartObjectsByPipelineId(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return List.of();
        }
        try {
            List<String> objects = new ArrayList<>();
            GroupedPathwayCollection.mongoCollection()
                    .distinct("startObject", new Document("pipelineId", pipelineId), String.class)
                    .into(objects);
            objects.sort(String.CASE_INSENSITIVE_ORDER);
            return objects;
        } catch (Exception e) {
            log.warn("Could not query distinct grouped pathway start objects for pipelineId {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            return List.of();
        }
    }

    @Override
    public List<String> findDistinctGroupedEndObjectsByPipelineId(String pipelineId) {
        if (pipelineId == null || pipelineId.isBlank()) {
            return List.of();
        }
        try {
            List<String> objects = new ArrayList<>();
            GroupedPathwayCollection.mongoCollection()
                    .distinct("endObject", new Document("pipelineId", pipelineId), String.class)
                    .into(objects);
            objects.sort(String.CASE_INSENSITIVE_ORDER);
            return objects;
        } catch (Exception e) {
            log.warn("Could not query distinct grouped pathway end objects for pipelineId {}: {}",
                    LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(e.getMessage()));
            return List.of();
        }
    }

    @Override
    public boolean updateGroupedPathwayFavorite(String pipelineId, String groupId, boolean favorite) {
        if (pipelineId == null || pipelineId.isBlank() || groupId == null || groupId.isBlank()) {
            return false;
        }
        GroupedPathwayCollection entity = GroupedPathwayCollection.find("pipelineId = ?1 and groupId = ?2", pipelineId, groupId).firstResult();
        if (entity != null) {
            entity.setFavorite(favorite);
            entity.update();
            log.info("Updated favorite status to {} for pipelineId: {}, groupId: {}",
                    favorite, LogSanitizer.sanitize(pipelineId), LogSanitizer.sanitize(groupId));
            return true;
        }
        return false;
    }

    private Document buildGroupedQuery(GroupedPathwaysQuery groupedQuery) {
        Document query = new Document("pipelineId", groupedQuery.pipelineId());
        if (Boolean.TRUE.equals(groupedQuery.favorite())) {
            query.append("favorite", true);
        }
        if (groupedQuery.startObject() != null && !groupedQuery.startObject().isBlank()) {
            query.append("startObject", groupedQuery.startObject().trim());
        }
        if (groupedQuery.endObject() != null && !groupedQuery.endObject().isBlank()) {
            query.append("endObject", groupedQuery.endObject().trim());
        }
        if (groupedQuery.containsObject() != null && !groupedQuery.containsObject().isBlank()) {
            query.append("objects.name", groupedQuery.containsObject());
        }
        if (groupedQuery.length() != null && groupedQuery.length() > 0) {
            query.append("length", groupedQuery.length());
        }
        if (groupedQuery.search() != null && !groupedQuery.search().isBlank()) {
            String escaped = Pattern.quote(groupedQuery.search().trim());
            Document regexDoc = new Document("$regex", escaped).append("$options", "i");
            query.append("$or", List.of(
                    new Document("groupId", regexDoc),
                    new Document("objects.name", regexDoc),
                    new Document("relations", regexDoc)
            ));
        }
        return query;
    }

    @Override
    public long countByPipelineId(String pipelineId) {
        return count("pipelineId", pipelineId);
    }

    @Override
    public long deleteByPipelineId(String pipelineId) {
        long deletedPathways = delete("pipelineId", pipelineId);
        long deletedGrouped = GroupedPathwayCollection.delete("pipelineId", pipelineId);
        PathwayGraphCollection.delete("pipelineId", pipelineId);
        log.info("Deleted {} pathways, {} grouped pathways, and graph for pipelineId: {}",
                deletedPathways, deletedGrouped, pipelineId);
        return deletedPathways;
    }
}
