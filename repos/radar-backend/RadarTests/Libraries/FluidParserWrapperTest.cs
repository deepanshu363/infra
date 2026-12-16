using NSubstitute;
using RadarBackend.Libraries;
using RadarBackend.Libraries.impl;

namespace RadarTests.Libraries
{
    [TestFixture]
    public class FluidParserWrapperTest
    {
        [Test]
        public void ParserErrorTest()
        {
            var fileUtils = Substitute.For<IFileUtils>();
            fileUtils.ReadFile("/test/test.liquid").Returns("{{ invalid syntax }}");
            var parser = new FluidParserWrapper(fileUtils);
            Assert.Throws<ApplicationException>(() => parser.Parse("/test/test.liquid", new { }));
            fileUtils.Received(1).ReadFile("/test/test.liquid");
        }

        [Test]
        public void ParserSuccessTest()
        {
            var fileUtils = Substitute.For<IFileUtils>();
            fileUtils.ReadFile("/test/test.liquid").Returns("<p>{{ test }}</p>");
            var parser = new FluidParserWrapper(fileUtils);
            string actual = parser.Parse("/test/test.liquid", new { test = "This test" });
            Assert.AreEqual("<p>This test</p>", actual);
            fileUtils.Received().ReadFile("/test/test.liquid");
        }
    }
}
