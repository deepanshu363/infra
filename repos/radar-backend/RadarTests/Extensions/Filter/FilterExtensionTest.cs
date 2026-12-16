using System.Collections;
using RadarBackend.Extensions.Filter;
using RadarBackend.Mocks;

namespace RadarTests.Extensions.Filter
{
    public class FilterExtensionTest
    {
        [Test, TestCaseSource(typeof(FilterExtensionTestCases))]
        public void FilterExtensionTests(FilterExtensionTestCase test)
        {
            var data = ExtensionMocks.GetData();
            var actual = data.Filter(test.filters).ToList();
            var expected = data.Where(test.control).ToList();
            Assert.IsTrue(actual.SequenceEqual(expected));
        }

        public class FilterExtensionTestCase
        {
            public List<RadarBackend.Models.Local.Build.Filter> filters;
            public Func<MockEntity, bool> control;

            public override string ToString()
            {
                if (filters == null)
                {
                    return "null";
                }
                return string.Join(", ", filters.Select(f => "[" + f.Column + " => " + f.Criteria + "]"));
            }
        }

        class FilterExtensionTestCases : IEnumerable
        {
            public IEnumerator GetEnumerator()
            {
                yield return new FilterExtensionTestCase { filters = null, control = x => true };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>(),
                    control = x => true,
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = null, Criteria = null },
                    },
                    control = x => false,
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = "Invalid", Criteria = "Invalid" },
                    },
                    control = x => true,
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = "Number", Criteria = "1,2,3" },
                        new RadarBackend.Models.Local.Build.Filter { Column = "Number", Criteria = "abc" },
                    },
                    control = x => false,
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = "Number", Criteria = "abc" },
                        new RadarBackend.Models.Local.Build.Filter { Column = "Number", Criteria = "1,2,3" },
                    },
                    control = x => false,
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = "Number", Criteria = "1,2,3" },
                        new RadarBackend.Models.Local.Build.Filter { Column = "Double", Criteria = "1" },
                    },
                    control = x => x.Number == 1 || x.Number == 2 || x.Number == 3,
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = "Double", Criteria = "1" },
                        new RadarBackend.Models.Local.Build.Filter { Column = "Number", Criteria = "1,2,3" },
                    },
                    control = x => x.Number == 1 || x.Number == 2 || x.Number == 3,
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = "Number", Criteria = "1,2,3" },
                    },
                    control = x => x.Number == 1 || x.Number == 2 || x.Number == 3,
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = "String", Criteria = "a,b,c" },
                    },
                    control = x => x.String.ToLower().Contains("a") || x.String.ToLower().Contains("b") || x.String.ToLower().Contains("c"),
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = "Date", Criteria = "2020/02/02-2020/02/05" },
                    },
                    control = x => x.Date >= new DateTime(2020, 02, 02) && x.Date < new DateTime(2020, 02, 06),
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = "Decimal", Criteria = "10" },
                    },
                    control = x => x.Decimal >= 10 && x.Decimal < 11,
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = null, Criteria = "3-7" },
                    },
                    control = x => x.Decimal >= 3 && x.Decimal < 8 || x.Number >= 3 && x.Number <= 7,
                };
                yield return new FilterExtensionTestCase
                {
                    filters = new List<RadarBackend.Models.Local.Build.Filter>
                    {
                        new RadarBackend.Models.Local.Build.Filter { Column = "Number", Criteria = ">=5" },
                        new RadarBackend.Models.Local.Build.Filter { Column = "String", Criteria = "a,b,c,d" },
                    },
                    control = x =>
                        (
                            x.String.ToLower().Contains("a")
                            || x.String.ToLower().Contains("b")
                            || x.String.ToLower().Contains("c")
                            || x.String.ToLower().Contains("d")
                        )
                        && x.Number >= 5,
                };
            }
        }
    }
}
