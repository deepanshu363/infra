using System.Linq.Expressions;

namespace RadarBackend.Extensions.Sort
{
    /// <summary>
    /// Linq extension that allows to sort collections that implement
    /// IQueryable given the name of a property as a string
    ///
    /// <seealso cref="RadarTests.Extensions"/>
    /// </summary>
    public static class SortExtension
    {
        /// <summary>
        /// Sorts source by sortColumn direction set by sortAscending.
        /// Does not sort if the given property name is not valid.
        /// </summary>
        /// <typeparam name="TEntity">The type of objects in the collection</typeparam>
        /// <param name="source">The collection to sort</param>
        /// <param name="sortProperty">The property by which to sort</param>
        /// <param name="sortAscending">Whether to sort in ascending or descending order</param>
        /// <returns>The sorted collection</returns>
        public static IQueryable<TEntity> Sort<TEntity>(this IQueryable<TEntity> source, string sortProperty, bool sortAscending = true)
        {
            if (sortProperty == null)
            {
                // Nothing to do
                return source;
            }
            string command = sortAscending ? "OrderBy" : "OrderByDescending";
            var type = typeof(TEntity);
            var property = type.GetProperty(sortProperty);
            if (property == null)
            {
                // Can't find sortProperty in TEntity
                return source;
            }
            var parameter = Expression.Parameter(type, "p");
            var propertyAccess = Expression.MakeMemberAccess(parameter, property);
            var orderByExpression = Expression.Lambda(propertyAccess, parameter);
            var resultExpression = Expression.Call(
                typeof(Queryable),
                command,
                new Type[] { type, property.PropertyType },
                source.Expression,
                Expression.Quote(orderByExpression)
            );
            return source.Provider.CreateQuery<TEntity>(resultExpression);
        }
    }
}
