using Newtonsoft.Json;

namespace ProvisionerTests
{
    public static class JsonAssert
    {
        public static void AreEqual(object expected, object actual)
        {
            var left = JsonConvert.SerializeObject(
                actual,
                Formatting.None,
                new JsonSerializerSettings { ReferenceLoopHandling = ReferenceLoopHandling.Ignore }
            );
            var right = JsonConvert.SerializeObject(
                expected,
                Formatting.None,
                new JsonSerializerSettings { ReferenceLoopHandling = ReferenceLoopHandling.Ignore }
            );
            Assert.That(left, Is.EqualTo(right));
        }
    }
}
