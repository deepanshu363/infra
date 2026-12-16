using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.Helpers;

namespace RadarTests.Extensions.Filter
{
    public class ExpressionHelperTest
    {
        private static Expression a = Expression.Parameter(typeof(string), "a");
        private static Expression b = Expression.Parameter(typeof(string), "b");
        private static Expression x = Expression.Parameter(typeof(bool), "x");
        private static Expression y = Expression.Parameter(typeof(bool), "y");

        [Test]
        public void ToLowerTest()
        {
            Assert.AreEqual("a.ToLower()", ExpressionHelper.ToLower(a).ToString());
        }

        [Test]
        public void ContainsTest()
        {
            Assert.AreEqual("a.Contains(b)", ExpressionHelper.Contains(a, b).ToString());
        }

        [Test]
        public void EqualsTest()
        {
            Assert.AreEqual("(x == y)", ExpressionHelper.Equals(x, y).ToString());
        }

        [Test]
        public void LogicalAndLeftNullTest()
        {
            Assert.AreEqual("y", ExpressionHelper.LogicalAnd(null, y).ToString());
        }

        [Test]
        public void LogicalAndRightNullTest()
        {
            Assert.AreEqual("x", ExpressionHelper.LogicalAnd(x, null).ToString());
        }

        [Test]
        public void LogicalAndTest()
        {
            Assert.AreEqual("(x And y)", ExpressionHelper.LogicalAnd(x, y).ToString());
        }

        [Test]
        public void LogicalOrLeftNullTest()
        {
            Assert.AreEqual("y", ExpressionHelper.LogicalOr(null, y).ToString());
        }

        [Test]
        public void LogicalOrRightNullTest()
        {
            Assert.AreEqual("x", ExpressionHelper.LogicalOr(x, null).ToString());
        }

        [Test]
        public void LogicalOrTest()
        {
            Assert.AreEqual("(x Or y)", ExpressionHelper.LogicalOr(x, y).ToString());
        }

        [Test]
        public void TypedNullTest()
        {
            Assert.AreEqual("Convert(null, String)", ExpressionHelper.TypedNull(typeof(string)).ToString());
        }

        [Test]
        public void IsNullOrEmptyStringTest()
        {
            Assert.AreEqual("((a == Convert(null, String)) Or (a == \"\"))", ExpressionHelper.IsNullOrEmptyString(a).ToString());
        }
    }
}
