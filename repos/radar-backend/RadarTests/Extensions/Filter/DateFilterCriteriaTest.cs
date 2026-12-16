using System.Collections;
using System.Globalization;
using System.Linq.Expressions;
using RadarBackend.Extensions.Filter.FilterCriteria;

namespace RadarTests.Extensions.Filter
{
    public class DateFilterCriteriaTest
    {
        public DateFilterCriteriaTest()
        {
            CultureInfo standardizedCulture = (CultureInfo)CultureInfo.CurrentCulture.Clone();
            standardizedCulture.DateTimeFormat.FullDateTimePattern = "dd/MM/yyyy HH:mm:ss";
            standardizedCulture.DateTimeFormat.DateSeparator = "/";
            standardizedCulture.DateTimeFormat.LongDatePattern = "dd/MM/yyyy HH:mm:ss";
            standardizedCulture.DateTimeFormat.ShortDatePattern = "dd/MM/yyyy";
            standardizedCulture.DateTimeFormat.TimeSeparator = ":";
            standardizedCulture.DateTimeFormat.LongTimePattern = "HH:mm:ss";
            standardizedCulture.DateTimeFormat.ShortTimePattern = "HH:mm:ss";
            Thread.CurrentThread.CurrentCulture = standardizedCulture;
            Thread.CurrentThread.CurrentUICulture = standardizedCulture;
        }

        [Test, TestCaseSource(typeof(ValidDateFilterCriteriaTestCases))]
        public void ValidDateFilterCriteriaTest(string source, string target)
        {
            var parameter = Expression.Parameter(typeof(DateTime), "x");
            var criteria = new DateFilterCriteria();
            criteria.SetProperty(parameter);
            var result = criteria.Apply(source).ToString();
            Assert.AreEqual(target, result, source);
        }

        [Test, TestCaseSource(typeof(InvalidDateFilterCriteriaTestCases))]
        public void InvalidDateFilterCriteriaTest(string source)
        {
            var parameter = Expression.Parameter(typeof(DateTime), "x");
            var criteria = new DateFilterCriteria();
            criteria.SetProperty(parameter);
            Assert.Catch(() => criteria.Apply(source), source);
        }
    }

    class ValidDateFilterCriteriaTestCases : IEnumerable
    {
        public IEnumerator GetEnumerator()
        {
            yield return new string[] { "2020/2", "((x >= 01/02/2020 00:00:00) And (x < 02/02/2020 00:00:00))" }; // FIXME: WTF, this should match the whole month
            yield return new string[] { "2020/2/2", "((x >= 02/02/2020 00:00:00) And (x < 03/02/2020 00:00:00))" };
            yield return new string[] { "2020/02/02", "((x >= 02/02/2020 00:00:00) And (x < 03/02/2020 00:00:00))" };
            yield return new string[] { "2020/02/02T13:38", "((x >= 02/02/2020 00:00:00) And (x < 03/02/2020 00:00:00))" };
            yield return new string[] { "=2020/02/02", "((x >= 02/02/2020 00:00:00) And (x < 03/02/2020 00:00:00))" };
            yield return new string[] { "==2020/02/02", "((x >= 02/02/2020 00:00:00) And (x < 03/02/2020 00:00:00))" };
            yield return new string[]
            {
                "2020/02/02,2020/03/02",
                "(((x >= 02/02/2020 00:00:00) And (x < 03/02/2020 00:00:00)) Or ((x >= 02/03/2020 00:00:00) And (x < 03/03/2020 00:00:00)))",
            };
            yield return new string[]
            {
                "=2020/02/02,=2020/03/02",
                "(((x >= 02/02/2020 00:00:00) And (x < 03/02/2020 00:00:00)) Or ((x >= 02/03/2020 00:00:00) And (x < 03/03/2020 00:00:00)))",
            };
            yield return new string[]
            {
                "<2020/02/02,2020/03/02-2020/04/02,>2020/05/02",
                "(((x < 02/02/2020 00:00:00) Or ((x >= 02/03/2020 00:00:00) And (x < 03/04/2020 00:00:00))) Or (x >= 03/05/2020 00:00:00))",
            };
            yield return new string[]
            {
                "<=2020/02/02,2020/03/02-2020/04/02,>=2020/05/02",
                "(((x < 03/02/2020 00:00:00) Or ((x >= 02/03/2020 00:00:00) And (x < 03/04/2020 00:00:00))) Or (x >= 02/05/2020 00:00:00))",
            };
            yield return new string[]
            {
                "=<2020/02/02,2020/03/02-2020/04/02,=>2020/05/02",
                "(((x < 03/02/2020 00:00:00) Or ((x >= 02/03/2020 00:00:00) And (x < 03/04/2020 00:00:00))) Or (x >= 02/05/2020 00:00:00))",
            };
        }
    }

    class InvalidDateFilterCriteriaTestCases : IEnumerable
    {
        public IEnumerator GetEnumerator()
        {
            yield return new string[] { "" };
            yield return new string[] { "abc" };
            yield return new string[] { "," };
            yield return new string[] { "2020" };
            yield return new string[] { ",2020/2/2" };
            yield return new string[] { "2020-02-02" };
        }
    }
}
