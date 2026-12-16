using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.Helpers;

namespace RadarBackend.Extensions.Filter.FilterCriteria
{
    /// <summary>
    /// Parses filter criteria and generates an expression
    /// to be used within the lambda predicate to filter
    /// a collection by a DateTime property.
    ///
    /// The data type we are dealing with is DateTime,
    /// but for the filter criteria we only accept dates.
    /// Therefore this class helps to match dates correctly
    /// truncating the time part of DateTime and over-riding
    /// the comparisons.
    /// </summary>
    public class DateFilterCriteria : BaseFilterCriteria<DateTime>
    {
        /// <summary>
        /// Truncates the time part of a DateTime.
        /// Optionally adds a day to date, to use it as an upper bound in comparisons.
        /// </summary>
        /// <param name="date">The date to truncate</param>
        /// <param name="roundUp">Whether to add a day to date</param>
        /// <returns>The truncated DateTime</returns>
        private DateTime Truncate(DateTime date, bool roundUp = false)
        {
            date = new DateTime(date.Year, date.Month, date.Day, 0, 0, 0, date.Kind);
            if (roundUp)
            {
                return date.AddDays(1);
            }
            return date;
        }

        protected override Expression GreaterThanOrEqual(DateTime value)
        {
            return MakeBinary(ExpressionType.GreaterThanOrEqual, Truncate(value));
        }

        protected override Expression GreaterThan(DateTime value)
        {
            return MakeBinary(ExpressionType.GreaterThanOrEqual, Truncate(value, true));
        }

        protected override Expression LessThanOrEqual(DateTime value)
        {
            return MakeBinary(ExpressionType.LessThan, Truncate(value, true));
        }

        protected override Expression LessThan(DateTime value)
        {
            return MakeBinary(ExpressionType.LessThan, Truncate(value));
        }

        protected override Expression Equal(DateTime value)
        {
            return ExpressionHelper.LogicalAnd(
                MakeBinary(ExpressionType.GreaterThanOrEqual, Truncate(value)),
                MakeBinary(ExpressionType.LessThan, Truncate(value, true))
            );
        }

        protected override Expression InRange(DateTime lowerBound, DateTime upperBound)
        {
            return ExpressionHelper.LogicalAnd(
                MakeBinary(ExpressionType.GreaterThanOrEqual, Truncate(lowerBound)),
                MakeBinary(ExpressionType.LessThan, Truncate(upperBound, true))
            );
        }
    }
}
