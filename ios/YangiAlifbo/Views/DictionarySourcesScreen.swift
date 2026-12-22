import SwiftUI

/// "Lugʻat manbalari": where the built-in word list comes from, with the licences.
struct DictionarySourcesScreen: View {

    var body: some View {
        List {
            Section {
                source("UzCrawl", detail: "sources.uzcrawl", url: "https://huggingface.co/datasets/tahrirchi/uz-crawl")
                source("Uzbek News Dataset", detail: "sources.news",
                       url: "https://huggingface.co/datasets/MLDataScientist/Uzbek_news_dataset")
                source("Common Voice", detail: "sources.commonvoice", url: "https://commonvoice.mozilla.org")
            }
        }
        .listStyle(.insetGrouped)
        .navigationTitle("sources.title")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func source(_ name: String, detail: LocalizedStringKey, url: String) -> some View {
        Button {
            AppLinks.open(URL(string: url)!)
        } label: {
            VStack(alignment: .leading, spacing: 3) {
                Text(verbatim: name)
                Text(detail)
                    .font(.caption)
                    .foregroundColor(.secondary)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
        }
        .foregroundColor(.primary)
        .appRow()
    }
}
