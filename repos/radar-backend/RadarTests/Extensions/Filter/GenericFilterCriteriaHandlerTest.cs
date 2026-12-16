using System.Linq.Expressions;
using NSubstitute;
using RadarBackend.Extensions.Filter.Handlers;
using RadarBackend.Extensions.Filter.Interfaces;

namespace RadarTests.Extensions.Filter
{
    public class DateFilterCriteriaHandlerTest
    {
        [Test]
        public void EmptyCriteriaWhenNullableTest()
        {
            IFilterCriteria mock = GetMock(true, false);
            var handler = new GenericFilterCriteriaHandler(mock);
            var parameter = Expression.Parameter(typeof(int?), "x");
            var result = handler.Handle(parameter, "").ToString();
            Assert.AreEqual("(x == Convert(null, Nullable`1))", result);
        }

        [Test]
        public void EmptyCriteriaWhenNotNullableTest()
        {
            IFilterCriteria mock = GetMock(false, false);
            var handler = new GenericFilterCriteriaHandler(mock);
            var parameter = Expression.Parameter(typeof(int?), "x");
            var result = handler.Handle(parameter, "").ToString();
            Assert.AreEqual("False", result);
        }

        [Test]
        public void InvalidCriteria()
        {
            IFilterCriteria mock = GetMock(true, true);
            var handler = new GenericFilterCriteriaHandler(mock);
            var parameter = Expression.Parameter(typeof(int?), "x");
            var result = handler.Handle(parameter, "MOCK").ToString();
            Assert.AreEqual("False", result);
        }

        [Test]
        public void ValidCriteria()
        {
            IFilterCriteria mock = GetMock(true, false);
            var handler = new GenericFilterCriteriaHandler(mock);
            var parameter = Expression.Parameter(typeof(int?), "x");
            var result = handler.Handle(parameter, "MOCK").ToString();
            Assert.AreEqual("\"MOCK\"", result);
        }

        private IFilterCriteria GetMock(bool isNullable, bool throws)
        {
            IFilterCriteria mock = Substitute.For<IFilterCriteria>();
            mock.IsNullable().Returns(x => isNullable);
            mock.GetUnderlyingType().Returns(x => typeof(int?));
            if (throws)
            {
                mock.Apply(Arg.Any<string>())
                    .Returns(x =>
                    {
                        throw new Exception();
                    });
            }
            else
            {
                mock.Apply(Arg.Any<string>()).Returns(x => Expression.Constant("MOCK"));
            }
            return mock;
        }
    }
}
