using System.Collections;
using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.FilterCriteria;

namespace RadarTests.Extensions.Filter
{
    [TestFixture]
    public class NullableIntegerFilterCriteriaTest
    {
        [Test, TestCaseSource(typeof(ValidNullableIntegerFilterCriteriaTestCases))]
        public void ValidNullableIntegerFilterCriteriaTest(string source, string target)
        {
            var parameter = Expression.Parameter(typeof(int?), "x");
            var criteria = new BaseFilterCriteria<int?>();
            criteria.SetProperty(parameter);
            var result = criteria.Apply(source).ToString();
            Assert.AreEqual(target, result, source);
        }

        [Test, TestCaseSource(typeof(InvalidNullableIntegerFilterCriteriaTestCases))]
        public void InvalidNullableIntegerFilterCriteriaTest(string source)
        {
            var parameter = Expression.Parameter(typeof(int?), "x");
            var criteria = new BaseFilterCriteria<int?>();
            criteria.SetProperty(parameter);
            Assert.Catch(() => criteria.Apply(source), source);
        }
    }

    class ValidNullableIntegerFilterCriteriaTestCases : IEnumerable
    {
        public IEnumerator GetEnumerator()
        {
            yield return new string[] { "", "(x == Convert(null, Nullable`1))" };
            yield return new string[] { "1", "(x == Convert(1, Nullable`1))" };
            yield return new string[] { "=1", "(x == Convert(1, Nullable`1))" };
            yield return new string[] { "==1", "(x == Convert(1, Nullable`1))" };
            yield return new string[] { "===1", "(x == Convert(1, Nullable`1))" };
            yield return new string[] { "1,3", "((x == Convert(1, Nullable`1)) Or (x == Convert(3, Nullable`1)))" };
            yield return new string[]
            {
                "1,,3",
                "(((x == Convert(1, Nullable`1)) Or (x == Convert(null, Nullable`1))) Or (x == Convert(3, Nullable`1)))",
            };
            yield return new string[] { "=1,=3", "((x == Convert(1, Nullable`1)) Or (x == Convert(3, Nullable`1)))" };
            yield return new string[]
            {
                "<3,10-20,>100",
                "(((x < Convert(3, Nullable`1)) Or ((x >= Convert(10, Nullable`1)) And (x <= Convert(20, Nullable`1)))) Or (x > Convert(100, Nullable`1)))",
            };
            yield return new string[]
            {
                "<=3,10-20,>=100",
                "(((x <= Convert(3, Nullable`1)) Or ((x >= Convert(10, Nullable`1)) And (x <= Convert(20, Nullable`1)))) Or (x >= Convert(100, Nullable`1)))",
            };
            yield return new string[]
            {
                "=<3,10-20,=>100",
                "(((x <= Convert(3, Nullable`1)) Or ((x >= Convert(10, Nullable`1)) And (x <= Convert(20, Nullable`1)))) Or (x >= Convert(100, Nullable`1)))",
            };
        }
    }

    class InvalidNullableIntegerFilterCriteriaTestCases : IEnumerable
    {
        public IEnumerator GetEnumerator()
        {
            yield return new string[] { "abc" };
            yield return new string[] { "-" };
            yield return new string[] { "10-" };
            yield return new string[] { "-10" };
            yield return new string[] { "-10-20" };
            yield return new string[] { "10-20-" };
            yield return new string[] { "10--20" };
        }
    }
}
