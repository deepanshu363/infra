using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.FilterCriteria;
using RadarBackend.Extensions.Filter.Handlers;
using RadarBackend.Extensions.Filter.Helpers;
using RadarBackend.Extensions.Filter.Interfaces;

namespace RadarBackend.Extensions.Filter
{
    /// <summary>
    /// Converts a list of Filter predicates into a lambda expression
    /// that can be used by the Where() method to sort a collection of TEntity.
    ///
    /// Works by matching the types in TEntity with supported data types
    /// and invokes the handler for a supported type to generate sub-expressions.
    ///
    /// Multiple sub-expression are combined using a logical AND, while multi-column
    /// searches (Filter.Column == null) apply a logical OR to all properties in TEntity.
    /// </summary>
    public class FilterPredicate
    {
        protected Dictionary<Type, IFilterCriteriaHandler> _handlers = new Dictionary<Type, IFilterCriteriaHandler>();

        /// <summary>
        /// Default constructor.
        ///
        /// Initialises the supported data types.
        /// </summary>
        public FilterPredicate()
        {
            _handlers[typeof(string)] = new StringFilterCriteriaHandler();
            _handlers[typeof(int?)] = new GenericFilterCriteriaHandler(new BaseFilterCriteria<int?>());
            _handlers[typeof(decimal)] = new GenericFilterCriteriaHandler(new DecimalFilterCriteria());
            _handlers[typeof(DateTime)] = new GenericFilterCriteriaHandler(new DateFilterCriteria());
        }

        /// <summary>
        /// Creates a lambda expression that represents the filters.
        /// </summary>
        /// <typeparam name="TEntity">The type of entity that will be filtered</typeparam>
        /// <param name="filters">A List of filters.</param>
        /// <returns>A lambda expression or null if no valid filters were applieds</returns>
        public Expression FilterByProperties<TEntity>(IEnumerable<Models.Local.Build.Filter> filters)
        {
            // Input parameter to the lambda expression
            var parameter = Expression.Parameter(typeof(TEntity), "x");

            // Placeholder for the body of the lambda expression
            Expression body = null;

            foreach (var filter in filters)
            {
                if (filter.Column == null) // Search in all columns
                {
                    // Get the definitions of all target properties
                    var properties = typeof(TEntity).GetProperties();
                    // Initialise subexpression
                    Expression allColumnSearch = null;
                    foreach (var property in properties)
                    {
                        // Type of the target property
                        var type = property.PropertyType;
                        // OR the subexpression with the previous one
                        allColumnSearch = ExpressionHelper.LogicalOr(
                            allColumnSearch,
                            FilterByPropertyName(parameter, type, property.Name, filter.Criteria)
                        );
                    }
                    // AND the search with the previous one
                    body = ExpressionHelper.LogicalAnd(body, allColumnSearch);
                }
                else
                {
                    // Get the definition of the target property
                    var property = typeof(TEntity).GetProperty(filter.Column);
                    if (property != null)
                    {
                        // Type of the target property
                        var type = property.PropertyType;
                        // AND the search with the previous one
                        body = ExpressionHelper.LogicalAnd(body, FilterByPropertyName(parameter, type, filter.Column, filter.Criteria));
                    }
                }
            }

            // No valid searches were performed
            if (body == null)
            {
                return null;
            }
            // Return the lambda expression
            return Expression.Lambda<Func<TEntity, bool>>(body, parameter);
        }

        /// <summary>
        /// Creates the predicate that represents the filter operation
        /// for one property of TEntity.
        /// </summary>
        /// <param name="parameter">The input parameter for the lambda expression</param>
        /// <param name="type">The type of the property the filter is being applied to</param>
        /// <param name="column">The property of TEntity that the filter is being applied to</param>
        /// <param name="criteria">The search criteria</param>
        /// <returns>A filter predicate or null if the data type is not supported</returns>
        protected Expression FilterByPropertyName(Expression parameter, Type type, string column, string criteria)
        {
            // The property of "x" specified by "column"
            var property = Expression.Property(parameter, column);
            // Perform the search
            if (_handlers.ContainsKey(type))
            {
                return _handlers[type].Handle(property, criteria);
            }
            else
            {
                // Ignore unexpected types instead of aborting the search
                return null;
            }
        }
    }
}
