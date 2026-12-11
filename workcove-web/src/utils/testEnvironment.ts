export interface TestEnvironmentWebsiteSource {
  name: string
  url: string
}

export function testEnvironmentValuesFromWebsite(
  website: TestEnvironmentWebsiteSource,
) {
  return {
    name: website.name.trim(),
    url: website.url.trim(),
  }
}
