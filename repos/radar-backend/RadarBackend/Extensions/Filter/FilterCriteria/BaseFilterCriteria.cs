using System.ComponentModel;
using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.Helpers;
using RadarBackend.Extensions.Filter.Interfaces;

namespace RadarBackend.Extensions.Filter.FilterCriteria
{
    /// <summary>
    /// Parses filter criteria and generates an expression
    /// to be used within the lambda predicate to filter
    /// a collection by a property of type T.
    ///
    /// Implements logical OR, is null, ranges and binary operations.
    ///
    /// This is usable out of the box for primitives,
    /// but for more complex types it is necessary to inherit from
    /// this class and over-ride the required methods.
    /// </summary>
    /// <typeparam name="T">The type of the property being filtered on</typeparam>
    public class BaseFilterCriteria<T> : IFilterCriteria
    {
        private Expression _property = null;

        /// <summary>
        /// Sets the property to be filtered on
        /// </summary>
        /// <param name="property">The property to be filtered on</param>
        public void SetProperty(Expression property)
        {
            _property = property;
        }

        /// <summary>
        /// Returns the underlying type of the property being filtered on
        /// </summary>
        /// <returns>The type of the underlying property</returns>
        public Type GetUnderlyingType()
        {
            return typeof(T);
        }

        /// <summary>
        /// Whether the type of the underlying property is nullable.
        ///
        /// This is relevant when deciding whether to accept
        /// nulls as valid filter criteria.
        /// </summary>
        /// <returns>True or False</returns>
        public bool IsNullable()
        {
            return Nullable.GetUnderlyingType(GetUnderlyingType()) != null;
        }

        /// <summary>
        /// Applies the filter criteria to the property being filtered
        /// on and returns the resulting predicate expression.
        /// </summary>
        /// <param name="criteria">The filter criteria to apply</param>
        /// <returns>The filter predicate expression</returns>
        public Expression Apply(string criteria)
        {
            if (_property == null)
            {
                throw new ArgumentNullException("property", "Filter criteria property not set.");
            }
            Expression expression = null;
            List<string> parts = criteria.Split(',').Select(s => s.Trim()).ToList();
            foreach (string part in parts)
            {
                expression = ExpressionHelper.LogicalOr(expression, ApplyPart(part));
            }
            return expression;
        }

        /// <summary>
        /// Applies a part of the filter criteria to the property being filtered
        /// on and returns the resulting predicate expression.
        /// </summary>
        /// <param name="part">A part of the filter criteria to apply</param>
        /// <returns>The filter predicate expression</returns>
        private Expression ApplyPart(string part)
        {
            T value;
            if (part.Trim() == "")
            {
                if (IsNullable())
                {
                    return ExpressionHelper.Equals(_property, ExpressionHelper.TypedNull(GetUnderlyingType()));
                }
                else
                {
                    throw new ArgumentNullException("Invalid empty value for filter criteria.");
                }
            }
            else if (part.StartsWith(">=") || part.StartsWith("=>"))
            {
                value = ParseValue(part.Substring(2));
                return GreaterThanOrEqual(value);
            }
            else if (part.StartsWith(">"))
            {
                value = ParseValue(part.Substring(1));
                return GreaterThan(value);
            }
            else if (part.StartsWith("<=") || part.StartsWith("=<"))
            {
                value = ParseValue(part.Substring(2));
                return LessThanOrEqual(value);
            }
            else if (part.StartsWith("<"))
            {
                value = ParseValue(part.Substring(1));
                return LessThan(value);
            }
            else if (part.Contains("-"))
            {
                string[] range = part.Split('-');
                if (range.Length != 2 || string.IsNullOrWhiteSpace(range[0]) || string.IsNullOrWhiteSpace(range[1]))
                {
                    throw new ArgumentOutOfRangeException($"Invalid range for filter criteria '{range}'.");
                }
                T lowerBound = ParseValue(range[0]);
                T upperBound = ParseValue(range[1]);
                return InRange(lowerBound, upperBound);
            }
            else
            {
                while (part.StartsWith("=")) // handles =, ==, ===, etc
                {
                    part = part.Substring(1);
                }
                value = ParseValue(part);
                return Equal(value);
            }
        }

        /// <summary>
        /// Parses a part of the filter criteria from a string to T
        /// </summary>
        /// <param name="value">The value to parse</param>
        /// <returns>The parsed value</returns>
        protected virtual T ParseValue(string value)
        {
            TypeConverter converter = TypeDescriptor.GetConverter(GetUnderlyingType());
            T result = (T)converter.ConvertFrom(value);
            return result;
        }

        /// <summary>
        /// Generates a binary expression that compares
        /// the property to a value from the filter criteria.
        ///
        /// See the virtual methods below.
        /// </summary>
        /// <param name="operation">The operation for which to generate the expression</param>
        /// <param name="value"></param>
        /// <returns>The filter predicate expression</returns>
        protected Expression MakeBinary(ExpressionType operation, T value)
        {
            if (IsNullable())
            {
                return Expression.MakeBinary(operation, _property, Expression.Convert(Expression.Constant(value), GetUnderlyingType()));
            }
            else
            {
                return Expression.MakeBinary(operation, _property, Expression.Constant(value));
            }
        }

        protected virtual Expression GreaterThanOrEqual(T value)
        {
            return MakeBinary(ExpressionType.GreaterThanOrEqual, value);
        }

        protected virtual Expression GreaterThan(T value)
        {
            return MakeBinary(ExpressionType.GreaterThan, value);
        }

        protected virtual Expression LessThanOrEqual(T value)
        {
            return MakeBinary(ExpressionType.LessThanOrEqual, value);
        }

        protected virtual Expression LessThan(T value)
        {
            return MakeBinary(ExpressionType.LessThan, value);
        }

        protected virtual Expression InRange(T lowerBound, T upperBound)
        {
            return ExpressionHelper.LogicalAnd(
                MakeBinary(ExpressionType.GreaterThanOrEqual, lowerBound),
                MakeBinary(ExpressionType.LessThanOrEqual, upperBound)
            );
        }

        protected virtual Expression Equal(T value)
        {
            return MakeBinary(ExpressionType.Equal, value);
        }
    }
}
