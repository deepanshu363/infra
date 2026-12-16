using System.Collections;
using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.FilterCriteria;

namespace RadarTests.Extensions.Filter
{
    [TestFixture]
    public class IntegerFilterCriteriaTest
    {
        [Test, TestCaseSource(typeof(ValidIntegerFilterCriteriaTestCases))]
        public void ValidIntegerFilterCriteriaTest(string source, string target)
        {
            var parameter = Expression.Parameter(typeof(int), "x");
            var criteria = new BaseFilterCriteria<int>();
            criteria.SetProperty(parameter);
            var result = criteria.Apply(source).ToString();
            Assert.AreEqual(target, result, source);
        }

        [Test, TestCaseSource(typeof(InvalidIntegerFilterCriteriaTestCases))]
        public void InvalidIntegerFilterCriteriaTest(string source)
        {
            var parameter = Expression.Parameter(typeof(int), "x");
            var criteria = new BaseFilterCriteria<int>();
            criteria.SetProperty(parameter);
            Assert.Catch(() => criteria.Apply(source), source);
        }

        [Test]
        public void IntegerFilterCriteriaWithoutPropertyTest()
        {
            var parameter = Expression.Parameter(typeof(int), "x");
            var criteria = new BaseFilterCriteria<int>();
            Assert.Throws<ArgumentNullException>(() => criteria.Apply("DUMMY"), "DUMMY");
        }
    }

    class ValidIntegerFilterCriteriaTestCases : IEnumerable
    {
        public IEnumerator GetEnumerator()
        {
            yield return new string[] { "1", "(x == 1)" };
            yield return new string[] { "=1", "(x == 1)" };
            yield return new string[] { "==1", "(x == 1)" };
            yield return new string[] { "===1", "(x == 1)" };
            yield return new string[] { "1,3", "((x == 1) Or (x == 3))" };
            yield return new string[] { "=1,=3", "((x == 1) Or (x == 3))" };
            yield return new string[] { "<3,10-20,>100", "(((x < 3) Or ((x >= 10) And (x <= 20))) Or (x > 100))" };
            yield return new string[] { "<=3,10-20,>=100", "(((x <= 3) Or ((x >= 10) And (x <= 20))) Or (x >= 100))" };
            yield return new string[] { "=<3,10-20,=>100", "(((x <= 3) Or ((x >= 10) And (x <= 20))) Or (x >= 100))" };
        }
    }

    class InvalidIntegerFilterCriteriaTestCases : IEnumerable
    {
        public IEnumerator GetEnumerator()
        {
            yield return new string[] { "" };
            yield return new string[] { "abc" };
            yield return new string[] { "1,,3" };
            yield return new string[] { "-" };
            yield return new string[] { "10-" };
            yield return new string[] { "-10" };
            yield return new string[] { "-10-20" };
            yield return new string[] { "10-20-" };
            yield return new string[] { "10--20" };
        }
    }
}
