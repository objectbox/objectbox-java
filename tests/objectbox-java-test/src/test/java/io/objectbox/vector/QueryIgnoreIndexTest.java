/*
 * Copyright 2026 ObjectBox Ltd. <https://objectbox.io>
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

package io.objectbox.vector;

import org.junit.Before;
import org.junit.Test;

import java.util.List;

import io.objectbox.query.PropertyQueryCondition;
import io.objectbox.query.Query;
import io.objectbox.query.QueryCondition;

import static java.util.Arrays.asList;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

/**
 * Tests the "ignore index" hint of conditions ({@link PropertyQueryCondition#ignoreIndex()}) and its {@link Query}
 * parameter setters, using the indexed category of {@link VectorEntity}. The hint must not change results.
 */
public class QueryIgnoreIndexTest extends AbstractVectorTest {

    private static final String ALIAS = "categories";
    /**
     * A broad filter: matches 9 of 10 objects.
     */
    private static final int[] BROAD_CATEGORIES = {0, 1, 2, 3, 4, 5, 6, 7, 8};

    @Before
    public void putEntities() {
        putVectorEntities(100);
    }

    private static QueryCondition<VectorEntity> nearest3() {
        return VectorEntity_.vector.nearestNeighbors(vector(49.2f), 3);
    }

    @Test
    public void ignoreIndex_condition_sameResults() {
        try (Query<VectorEntity> indexed = vectorBox().query(VectorEntity_.category.equal(2)).build();
             Query<VectorEntity> ignored = vectorBox().query(VectorEntity_.category.equal(2).ignoreIndex()).build()) {
            long[] expected = indexed.findIds();
            assertEquals(10, expected.length);
            assertEquals(asList(box(expected)), asList(box(ignored.findIds())));
            assertEquals(10, ignored.count());
        }
    }

    @Test
    public void ignoreIndex_filterOfNearestNeighbors_sameResults() {
        try (Query<VectorEntity> indexed = vectorBox().query(
                VectorEntity_.category.oneOf(BROAD_CATEGORIES).and(nearest3())).build();
             Query<VectorEntity> ignored = vectorBox().query(
                     VectorEntity_.category.oneOf(BROAD_CATEGORIES).ignoreIndex().and(nearest3())).build()) {
            // 49 has category 9, which the filter excludes
            List<String> expected = asList("50", "48", "51");
            assertEquals(expected, names(indexed.findWithScores()));
            assertEquals(expected, names(ignored.findWithScores()));
        }
    }

    @Test
    public void ignoreIndex_withAliasAndInOrGroup_sameResults() {
        try (Query<VectorEntity> query = vectorBox().query(
                VectorEntity_.category.equal(2).ignoreIndex().alias(ALIAS)
                        .or(VectorEntity_.category.equal(3).ignoreIndex())).build()) {
            assertEquals(20, query.count());
            // The alias still works
            query.setParameter(ALIAS, 4);
            assertEquals(20, query.count());
            query.setParameter(ALIAS, 3);
            assertEquals(10, query.count());
        }
    }

    @Test
    public void ignoreIndex_propertyWithoutIndex_sameResults() {
        try (Query<VectorEntity> query = vectorBox().query(VectorEntity_.name.equal("42").ignoreIndex()).build()) {
            assertEquals(1, query.count());
        }
    }

    @Test
    public void ignoreIndex_nearestNeighbors_throws() {
        assertThrows(IllegalArgumentException.class, () -> VectorEntity_.vector.nearestNeighbors(vector(1), 3)
                .ignoreIndex());
    }

    @Test
    public void setParameterIgnoreIndex_onAndOff_sameResults() {
        try (Query<VectorEntity> query = vectorBox().query(
                VectorEntity_.category.oneOf(BROAD_CATEGORIES).alias(ALIAS).and(nearest3())).build()) {
            List<String> expected = asList("50", "48", "51");
            assertEquals(expected, names(query.findWithScores()));

            query.setParameterIgnoreIndex(VectorEntity_.category, true);
            assertEquals("property on", expected, names(query.findWithScores()));
            query.setParameterIgnoreIndex(VectorEntity_.category, false);
            assertEquals("property off", expected, names(query.findWithScores()));

            query.setParameterIgnoreIndex(ALIAS, true);
            assertEquals("alias on", expected, names(query.findWithScores()));
            // Other values with the hint on: a narrow filter
            query.setParameter(ALIAS, new int[]{9});
            assertEquals("alias on, narrow", asList("49", "59", "39"), names(query.findWithScores()));
            query.setParameterIgnoreIndex(ALIAS, false);
            assertEquals("alias off, narrow", asList("49", "59", "39"), names(query.findWithScores()));
        }
    }

    @Test
    public void setParameterIgnoreIndex_noMatchingCondition_throws() {
        try (Query<VectorEntity> query = vectorBox().query(
                VectorEntity_.category.equal(2).and(nearest3())).build()) {
            assertThrows(IllegalArgumentException.class,
                    () -> query.setParameterIgnoreIndex(VectorEntity_.name, true));
            assertThrows(IllegalArgumentException.class,
                    () -> query.setParameterIgnoreIndex("unknown", true));
            // A nearest neighbor condition requires its index
            assertThrows(IllegalArgumentException.class,
                    () -> query.setParameterIgnoreIndex(VectorEntity_.vector, true));
        }
    }

    @Test
    public void setParameterIgnoreIndex_closedQuery_throws() {
        Query<VectorEntity> query = vectorBox().query(VectorEntity_.category.equal(2)).build();
        query.close();
        assertThrows(IllegalStateException.class, () -> query.setParameterIgnoreIndex(VectorEntity_.category, true));
        assertThrows(IllegalStateException.class, () -> query.setParameterIgnoreIndex(ALIAS, true));
    }

    private static Long[] box(long[] ids) {
        Long[] boxed = new Long[ids.length];
        for (int i = 0; i < ids.length; i++) boxed[i] = ids[i];
        return boxed;
    }
}
