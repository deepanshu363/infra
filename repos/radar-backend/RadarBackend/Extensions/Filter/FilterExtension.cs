using System.Linq.Expressions;

namespace RadarBackend.Extensions.Filter
{
    /// <summary>
    /// Linq extension that allows to filter collections that implement
    /// IQueryable given a list of Filter predicates.
    /// </summary>
    public static class FilterExtension
    {
        private static FilterPredicate filterHelper = new FilterPredicate();

        /// <summary>
        /// Filters source using the given filters
        /// </summary>
        /// <typeparam name="TEntity">The type of objects in the collection</typeparam>
        /// <param name="source">The collection to filter</param>
        /// <param name="filters">The list of Filter predicates</param>
        /// <returns>The filtered collection</returns>
        public static IQueryable<TEntity> Filter<TEntity>(this IQueryable<TEntity> source, IEnumerable<Models.Local.Build.Filter> filters)
        {
            // Nothing to do
            if (filters == null || filters.Count() == 0)
            {
                return source;
            }
            // Construct the filter expression
            var lambda = filterHelper.FilterByProperties<TEntity>(filters);
            // No valid searches were performed
            if (lambda == null)
            {
                return source;
            }
            // Call "Where" with the lambda predicate
            var type = typeof(TEntity);
            var resultExpression = Expression.Call(
                typeof(Queryable),
                "Where",
                new Type[] { type },
                source.Expression,
                Expression.Quote(lambda)
            );
            return source.Provider.CreateQuery<TEntity>(resultExpression);
        }
    }
}
