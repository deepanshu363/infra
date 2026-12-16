using System.Collections;
using RadarBackend.Extensions.Sort;
using RadarBackend.Mocks;

namespace RadarTests.Extensions.Sort
{
    public class SortExtensionTest
    {
        [Test, TestCaseSource(typeof(SortExtensionTestCases))]
        public void SortExtensionTests(SortExtensionTestCase test)
        {
            var data = ExtensionMocks.GetData();
            var actual = data.Sort(test.sortColumn, test.sortAscending).ToList();
            var expected = test.control(data).ToList();
            Assert.IsTrue(actual.SequenceEqual(expected));
        }

        public class SortExtensionTestCase
        {
            public string sortColumn;
            public bool sortAscending;
            public Func<IQueryable<MockEntity>, IQueryable<MockEntity>> control;

            public override string ToString()
            {
                return $"{sortColumn} -> {sortAscending}";
            }
        }

        class SortExtensionTestCases : IEnumerable
        {
            public IEnumerator GetEnumerator()
            {
                yield return new SortExtensionTestCase
                {
                    sortColumn = null,
                    sortAscending = true,
                    control = x => x,
                };
                yield return new SortExtensionTestCase
                {
                    sortColumn = "INVALID",
                    sortAscending = true,
                    control = x => x,
                };
                yield return new SortExtensionTestCase
                {
                    sortColumn = "Number",
                    sortAscending = true,
                    control = x => x.OrderBy(y => y.Number),
                };
                yield return new SortExtensionTestCase
                {
                    sortColumn = "String",
                    sortAscending = true,
                    control = x => x.OrderBy(y => y.String),
                };
                yield return new SortExtensionTestCase
                {
                    sortColumn = "Date",
                    sortAscending = true,
                    control = x => x.OrderBy(y => y.Date),
                };
                yield return new SortExtensionTestCase
                {
                    sortColumn = "Decimal",
                    sortAscending = true,
                    control = x => x.OrderBy(y => y.Decimal),
                };
                yield return new SortExtensionTestCase
                {
                    sortColumn = "Number",
                    sortAscending = false,
                    control = x => x.OrderByDescending(y => y.Number),
                };
                yield return new SortExtensionTestCase
                {
                    sortColumn = "String",
                    sortAscending = false,
                    control = x => x.OrderByDescending(y => y.String),
                };
                yield return new SortExtensionTestCase
                {
                    sortColumn = "Date",
                    sortAscending = false,
                    control = x => x.OrderByDescending(y => y.Date),
                };
                yield return new SortExtensionTestCase
                {
                    sortColumn = "Decimal",
                    sortAscending = false,
                    control = x => x.OrderByDescending(y => y.Decimal),
                };
            }
        }
    }
}
