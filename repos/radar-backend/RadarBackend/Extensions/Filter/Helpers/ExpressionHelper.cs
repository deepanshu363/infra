using System.Linq.Expressions;

namespace RadarBackend.Extensions.Filter.Helpers
{
    /// <summary>
    /// Static helpers for creating Expressions
    /// </summary>
    public class ExpressionHelper
    {
        public static Expression ToLower(Expression expression)
        {
            var toLower = typeof(string).GetMethod("ToLower", Type.EmptyTypes);
            return Expression.Call(expression, toLower);
        }

        public static Expression Contains(Expression haystack, Expression needle)
        {
            var contains = typeof(string).GetMethod("Contains", new[] { typeof(string) });
            return Expression.Call(haystack, contains, needle);
        }

        public static Expression Equals(Expression left, Expression right)
        {
            return Expression.MakeBinary(ExpressionType.Equal, left, right);
        }

        private static Expression LogicalOperation(ExpressionType operation, Expression left, Expression right)
        {
            if (left == null)
            {
                return right;
            }
            if (right == null)
            {
                return left;
            }
            return Expression.MakeBinary(operation, left, right);
        }

        public static Expression LogicalAnd(Expression left, Expression right)
        {
            return LogicalOperation(ExpressionType.And, left, right);
        }

        public static Expression LogicalOr(Expression left, Expression right)
        {
            return LogicalOperation(ExpressionType.Or, left, right);
        }

        public static Expression TypedNull(Type type)
        {
            return Expression.Convert(Expression.Constant(null), type);
        }

        public static Expression IsNullOrEmptyString(Expression expression)
        {
            return LogicalOr(Equals(expression, TypedNull(typeof(string))), Equals(expression, Expression.Constant("")));
        }
    }
}
