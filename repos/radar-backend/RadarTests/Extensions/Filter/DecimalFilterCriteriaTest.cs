using System.Collections;
using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.FilterCriteria;

namespace RadarTests.Extensions.Filter
{
    public class DecimalFilterCriteriaTest
    {
        [Test, TestCaseSource(typeof(ValidDecimalFilterCriteriaTestCases))]
        public void ValidDecimalFilterCriteriaTest(string source, string target)
        {
            var parameter = Expression.Parameter(typeof(decimal), "x");
            var criteria = new DecimalFilterCriteria();
            criteria.SetProperty(parameter);
            var result = criteria.Apply(source).ToString();
            Assert.AreEqual(target, result, source);
        }

        [Test, TestCaseSource(typeof(InvalidDecimalFilterCriteriaTestCases))]
        public void InvalidDecimalFilterCriteriaTest(string source)
        {
            var parameter = Expression.Parameter(typeof(decimal), "x");
            var criteria = new DecimalFilterCriteria();
            criteria.SetProperty(parameter);
            Assert.Catch(() => criteria.Apply(source), source);
        }
    }

    class ValidDecimalFilterCriteriaTestCases : IEnumerable
    {
        public IEnumerator GetEnumerator()
        {
            yield return new string[] { "1.1", "(x == 1.0001)" };
            yield return new string[] { "1.01", "(x == 1.0001)" };
            yield return new string[] { "1.10", "(x == 1.001)" };
            yield return new string[] { "1.100", "(x == 1.01)" };
            yield return new string[] { "1.1000", "(x == 1.1)" };
            yield return new string[] { "1", "((x >= 1) And (x < 2))" };
            yield return new string[] { "1.0", "((x >= 1) And (x < 2))" };
            yield return new string[] { "=1", "((x >= 1) And (x < 2))" };
            yield return new string[] { "==1", "((x >= 1) And (x < 2))" };
            yield return new string[] { "===1", "((x >= 1) And (x < 2))" };
            yield return new string[] { "1.3,3.1", "((x == 1.0003) Or (x == 3.0001))" };
            yield return new string[] { "=1,=3", "(((x >= 1) And (x < 2)) Or ((x >= 3) And (x < 4)))" };
            yield return new string[] { "<3,10-20,>100", "(((x < 3) Or ((x >= 10) And (x < 21))) Or (x >= 101))" };
            yield return new string[]
            {
                "<3.10,10.10-20.10,>100.10",
                "(((x < 3.001) Or ((x >= 10.001) And (x <= 20.001))) Or (x > 100.001))",
            };
            yield return new string[] { "<=3,10-20,>=100", "(((x < 4) Or ((x >= 10) And (x < 21))) Or (x >= 100))" };
            yield return new string[]
            {
                "<=3.10,10.10-20.10,>=100.10",
                "(((x <= 3.001) Or ((x >= 10.001) And (x <= 20.001))) Or (x >= 100.001))",
            };
        }
    }

    class InvalidDecimalFilterCriteriaTestCases : IEnumerable
    {
        public IEnumerator GetEnumerator()
        {
            yield return new string[] { "" };
            yield return new string[] { "abc" };
            yield return new string[] { ".03" };
            yield return new string[] { "1,,3" };
            yield return new string[] { "1.1,,3.1" };
            yield return new string[] { "-" };
            yield return new string[] { "1.0-" };
            yield return new string[] { "-1.0" };
            yield return new string[] { "-1.0-2.0" };
            yield return new string[] { "1.0-2.0-" };
            yield return new string[] { "1.0--2.0" };
        }
    }
}
