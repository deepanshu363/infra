using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.Helpers;
using RadarBackend.Extensions.Filter.Interfaces;

namespace RadarBackend.Extensions.Filter.Handlers
{
    /// <summary>
    /// This handler guards any implementations of IFilterCriteria
    /// from nulls and invalid criteria.
    ///
    /// <seealso cref="FilterCriteria.BaseFilterCriteria{T}"/>
    /// </summary>
    public class GenericFilterCriteriaHandler(IFilterCriteria filterCriteria) : IFilterCriteriaHandler
    {
        /// <summary>
        /// Handles a call to _filterCriteria.Apply()
        /// </summary>
        /// <param name="property">The property to filter on</param>
        /// <param name="criteria">The criteria to filter by</param>
        /// <returns></returns>
        public Expression Handle(Expression property, string criteria)
        {
            if (string.IsNullOrWhiteSpace(criteria))
            {
                if (filterCriteria.IsNullable())
                {
                    // For a null perform an exact match
                    return ExpressionHelper.Equals(property, ExpressionHelper.TypedNull(filterCriteria.GetUnderlyingType()));
                }
                else
                {
                    // Can't support nulls if type is not nullable
                    return Expression.Constant(false);
                }
            }
            else
            {
                try
                {
                    // Parse and apply the filter criteria
                    filterCriteria.SetProperty(property);
                    return filterCriteria.Apply(criteria);
                }
                catch
                {
                    // Invalid criteria!
                    // Let's just say we didn't find anything
                    // or we will break multi-column searches.
                    return Expression.Constant(false);
                }
            }
        }
    }
}
