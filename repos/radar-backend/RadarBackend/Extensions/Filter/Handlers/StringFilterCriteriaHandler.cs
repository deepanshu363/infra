using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.Helpers;
using RadarBackend.Extensions.Filter.Interfaces;

namespace RadarBackend.Extensions.Filter.Handlers
{
    /// <summary>
    /// Custom filter criteria handler for string Typed properties.
    ///
    /// Implements a logical OR on commas, as well as a case-insensitive
    /// sub string match and negations.
    /// </summary>
    public class StringFilterCriteriaHandler : IFilterCriteriaHandler
    {
        /// <summary>
        /// Handles the generation of the filter predicate expression
        /// for a given property and criteria.
        /// </summary>
        /// <param name="property">The property to filter on</param>
        /// <param name="criteria">The criteria to filter by</param>
        /// <returns>The filter predicate expression</returns>
        public Expression Handle(Expression property, string criteria)
        {
            if (string.IsNullOrEmpty(criteria))
            {
                // For a null match null or empty string
                return ExpressionHelper.IsNullOrEmptyString(property);
            }
            Expression expression = null;
            List<string> parts = criteria.Split(',').Select(s => s.Trim()).ToList();
            foreach (string part in parts)
            {
                expression = ExpressionHelper.LogicalOr(expression, HandlePart(property, part));
            }
            return expression;
        }

        /// <summary>
        /// Handles the generation of the filter predicate expression
        /// for a given property and part of a criteria.
        /// </summary>
        /// <param name="property">The property to filter on</param>
        /// <param name="criteriaPart">The criteria to filter by</param>
        /// <returns>The filter predicate expression</returns>
        private Expression HandlePart(Expression property, string criteriaPart)
        {
            if (string.IsNullOrEmpty(criteriaPart))
            {
                // For a null match null or empty string
                return ExpressionHelper.IsNullOrEmptyString(property);
            }
            else if (criteriaPart.StartsWith("!"))
            {
                // For a negated string call "ToLower" followed by "Contains", then negate the result
                return Expression.Not(
                    ExpressionHelper.Contains(ExpressionHelper.ToLower(property), Expression.Constant(criteriaPart.Substring(1)))
                );
            }
            else
            {
                // For a string call "ToLower" followed by "Contains"
                return ExpressionHelper.Contains(ExpressionHelper.ToLower(property), Expression.Constant(criteriaPart));
            }
        }
    }
}
