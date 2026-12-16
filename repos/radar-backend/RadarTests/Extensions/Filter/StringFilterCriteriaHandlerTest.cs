using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.Handlers;

namespace RadarTests.Extensions.Filter
{
    [TestFixture]
    public class StringCriteriaHandlerTest
    {
        [Test]
        public void EmptyCriteriaTest()
        {
            var handler = new StringFilterCriteriaHandler();
            var parameter = Expression.Parameter(typeof(string), "x");
            var result = handler.Handle(parameter, "").ToString();
            Assert.AreEqual("((x == Convert(null, String)) Or (x == \"\"))", result);
        }

        [Test]
        public void ValidCriteria()
        {
            var handler = new StringFilterCriteriaHandler();
            var parameter = Expression.Parameter(typeof(string), "x");
            var result = handler.Handle(parameter, "TEST").ToString();
            Assert.AreEqual("x.ToLower().Contains(\"TEST\")", result);
        }

        [Test]
        public void NegatedValidCriteria()
        {
            var handler = new StringFilterCriteriaHandler();
            var parameter = Expression.Parameter(typeof(string), "x");
            var result = handler.Handle(parameter, "!TEST").ToString();
            Assert.AreEqual("Not(x.ToLower().Contains(\"TEST\"))", result);
        }

        [Test]
        public void CompoundValidCriteriaWithNull()
        {
            var handler = new StringFilterCriteriaHandler();
            var parameter = Expression.Parameter(typeof(string), "x");
            var result = handler.Handle(parameter, "DUMMY,,!TEST").ToString();
            Assert.AreEqual(
                "((x.ToLower().Contains(\"DUMMY\") Or ((x == Convert(null, String)) Or (x == \"\"))) Or Not(x.ToLower().Contains(\"TEST\")))",
                result
            );
        }
    }
}
