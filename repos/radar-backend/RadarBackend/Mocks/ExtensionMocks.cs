namespace RadarBackend.Mocks
{
    public class MockEntity
    {
        public int? Number { get; set; }
        public string String { get; set; }
        public DateTime Date { get; set; }
        public decimal Decimal { get; set; }
        public double? Double { get; set; }
    }

    public class ExtensionMocks
    {
        public static IQueryable<MockEntity> GetData()
        {
            return new MockEntity[]
            {
                new MockEntity
                {
                    Number = 4,
                    String = "BBB",
                    Date = new DateTime(2020, 02, 07),
                    Decimal = 11.1M,
                },
                new MockEntity
                {
                    Number = 6,
                    String = "DDD",
                    Date = new DateTime(2020, 02, 06),
                    Decimal = 11.0M,
                },
                new MockEntity
                {
                    Number = 5,
                    String = "JJJ",
                    Date = new DateTime(2020, 02, 02),
                    Decimal = 11.2M,
                },
                new MockEntity
                {
                    Number = 1,
                    String = "GGG",
                    Date = new DateTime(2020, 02, 01),
                    Decimal = 10.4M,
                },
                new MockEntity
                {
                    Number = 8,
                    String = "AAA",
                    Date = new DateTime(2020, 02, 05),
                    Decimal = 10.5M,
                },
                new MockEntity
                {
                    Number = 7,
                    String = "CCC",
                    Date = new DateTime(2020, 02, 03),
                    Decimal = 10.0M,
                },
                new MockEntity
                {
                    Number = 9,
                    String = "HHH",
                    Date = new DateTime(2020, 02, 08),
                    Decimal = 11.0M,
                },
                new MockEntity
                {
                    Number = 2,
                    String = "FFF",
                    Date = new DateTime(2020, 02, 10),
                    Decimal = 11.0M,
                },
                new MockEntity
                {
                    Number = 0,
                    String = "EEE",
                    Date = new DateTime(2020, 02, 09),
                    Decimal = 11.1M,
                },
                new MockEntity
                {
                    Number = 3,
                    String = "JJJ",
                    Date = new DateTime(2020, 02, 04),
                    Decimal = 11.2M,
                },
            }.AsQueryable();
        }
    }
}
