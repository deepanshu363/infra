using System.Linq.Expressions;
using NSubstitute;
using RadarBackend.Extensions.Filter;
using RadarBackend.Extensions.Filter.Interfaces;

namespace RadarTests.Extensions.Filter
{
    public class FilterPredicateTest : FilterPredicate
    {
        private class MockType
        {
            public int FirstNumber { get; set; }
            public int SecondNumber { get; set; }
        }

        private static Type type = typeof(MockType);
        private static Expression parameter = Expression.Parameter(type, "p");

        public FilterPredicateTest()
            : base()
        {
            var mock = Substitute.For<IFilterCriteriaHandler>();
            mock.Handle(Arg.Any<Expression>(), Arg.Any<string>()).Returns(x => Expression.Constant(true));
            _handlers = new Dictionary<Type, IFilterCriteriaHandler> { { typeof(int), mock } };
        }

        [Test]
        public void FilterByPropertyNameTest()
        {
            Assert.AreEqual("True", FilterByPropertyName(parameter, typeof(int), "FirstNumber", "123").ToString());
        }

        [Test]
        public void FilterByPropertyNameWithoutHandlerTest()
        {
            Assert.IsNull(FilterByPropertyName(parameter, typeof(string), "FirstNumber", "123"));
        }

        [Test]
        public void FilterByPropertiesOnZeroColumnsTest()
        {
            Assert.IsNull(FilterByProperties<MockType>(new List<RadarBackend.Models.Local.Build.Filter>()));
        }

        [Test]
        public void FilterByPropertiesOnOneColumnTest()
        {
            var filters = new List<RadarBackend.Models.Local.Build.Filter>
            {
                new RadarBackend.Models.Local.Build.Filter { Column = "FirstNumber", Criteria = "123" },
            };
            Assert.AreEqual("x => True", FilterByProperties<MockType>(filters).ToString());
        }

        [Test]
        public void FilterByPropertiesOnOneColumnWithTwoCriteriasTest()
        {
            var filters = new List<RadarBackend.Models.Local.Build.Filter>
            {
                new RadarBackend.Models.Local.Build.Filter { Column = "FirstNumber", Criteria = "123" },
                new RadarBackend.Models.Local.Build.Filter { Column = "FirstNumber", Criteria = "123" },
            };
            Assert.AreEqual("x => (True And True)", FilterByProperties<MockType>(filters).ToString());
        }

        [Test]
        public void FilterByPropertiesOnAllColumnsTest()
        {
            var filters = new List<RadarBackend.Models.Local.Build.Filter>
            {
                new RadarBackend.Models.Local.Build.Filter { Column = null, Criteria = "123" },
            };
            Assert.AreEqual("x => (True Or True)", FilterByProperties<MockType>(filters).ToString());
        }
    }
}
