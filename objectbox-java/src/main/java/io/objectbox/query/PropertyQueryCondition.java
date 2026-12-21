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

package io.objectbox.query;

import io.objectbox.Property;
import io.objectbox.annotation.HnswIndex;

/**
 * A condition on a {@link Property}, which can have an alias to allow referring to it later.
 */
public interface PropertyQueryCondition<T> extends QueryCondition<T> {

    /**
     * Assigns an alias to this condition that can later be used with the {@link Query} setParameter methods.
     */
    QueryCondition<T> alias(String name);

    /**
     * A hint to not look up this condition in the index of its property, but to check it for each object instead.
     * The results of the query are the same; only how it runs changes.
     * <p>
     * Use this only for a condition that matches most objects, where the index lookup costs more than it saves. This
     * is typical for a broad filter of a nearest neighbor search:
     * <pre>{@code
     * box.query(Chunk_.fileKey.oneOf(keys).ignoreIndex()
     *         .and(Chunk_.embedding.nearestNeighbors(vector, 10)))
     *     .build();
     * }</pre>
     * To also set an alias, call this first: {@code condition.ignoreIndex().alias("keys")}.
     * <p>
     * Do not use it for a filter that matches only a few objects: the nearest neighbor search can then no longer find
     * the matches with the index and compare them all exactly (see {@link HnswIndex#bruteForceMaxCandidates()}).
     * <p>
     * The hint has no effect if the property has no index or if the condition is part of an OR group. A built query
     * can switch it with {@link Query#setParameterIgnoreIndex(Property, boolean)}.
     *
     * @throws IllegalArgumentException for a nearest neighbor condition (it requires its index).
     */
    PropertyQueryCondition<T> ignoreIndex();

}
