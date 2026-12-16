using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.Helpers;

namespace RadarBackend.Extensions.Filter.FilterCriteria
{
    /// <summary>
    /// Parses filter criteria and generates an expression
    /// to be used within the lambda predicate to filter
    /// a collection by a decimal property.
    ///
    /// The reason that this class exists is to "fudge" the BuildNumber
    /// property on V_HighLevelBuildReportsForComponent, which
    /// concatenates the build number and package number divided by 10000.
    /// Here we divide the fractional part of the NuildNumber in the filter
    /// criteria by 10000.
    ///
    /// This allows us to do math on build numbers, which were previously
    /// implemented as strings and lacked this functionality.
    ///
    /// In comparisons, when a fractional part is absent, the expressions
    /// are adjusted to match on the integer part of the property only.
    ///
    /// <seealso cref="Models.Build.MappedHighLevelBuildReportsForComponent"/>
    /// </summary>
    public class DecimalFilterCriteria : BaseFilterCriteria<decimal>
    {
        /// <summary>
        /// "Fudges" the build number coming from the filter criteria
        /// so that it matches what's in V_HighLevelBuildReportsForComponent.
        /// </summary>
        /// <param name="value">The value to parse</param>
        /// <returns>The parsed value</returns>
        protected override decimal ParseValue(string value)
        {
            if (!string.IsNullOrWhiteSpace(value) && value.IndexOf('.') > -1)
            {
                string[] number = value.Split('.');
                if (number.Length != 2 || string.IsNullOrWhiteSpace(number[0]) || string.IsNullOrWhiteSpace(number[1]))
                {
                    throw new ArgumentOutOfRangeException($"Invalid value for search criteria '{number}'.");
                }
                int whole = int.Parse(number[0]);
                int fractional = int.Parse(number[1]);
                return whole + (decimal)fractional / 10000;
            }
            return base.ParseValue(value);
        }

        /// <summary>
        /// Whether a decimal value has a fractional part
        /// </summary>
        /// <param name="value">The value to check</param>
        /// <returns>True or False</returns>
        private bool HasFractionalPart(decimal value)
        {
            return value - (int)value > 0;
        }

        protected override Expression GreaterThan(decimal value)
        {
            if (!HasFractionalPart(value))
            {
                return MakeBinary(ExpressionType.GreaterThanOrEqual, value + 1);
            }
            return base.GreaterThan(value);
        }

        protected override Expression LessThanOrEqual(decimal value)
        {
            if (!HasFractionalPart(value))
            {
                return MakeBinary(ExpressionType.LessThan, value + 1);
            }
            return base.LessThanOrEqual(value);
        }

        protected override Expression InRange(decimal lowerBound, decimal upperBound)
        {
            if (!HasFractionalPart(upperBound))
            {
                return ExpressionHelper.LogicalAnd(
                    MakeBinary(ExpressionType.GreaterThanOrEqual, lowerBound),
                    MakeBinary(ExpressionType.LessThan, upperBound + 1)
                );
            }
            return base.InRange(lowerBound, upperBound);
        }

        protected override Expression Equal(decimal value)
        {
            if (!HasFractionalPart(value))
            {
                return ExpressionHelper.LogicalAnd(
                    MakeBinary(ExpressionType.GreaterThanOrEqual, value),
                    MakeBinary(ExpressionType.LessThan, value + 1)
                );
            }
            return base.Equal(value);
        }
    }
}
