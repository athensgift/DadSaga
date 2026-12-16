import DesignSystem

extension ArtNode {
    /// The same tree with the node at `path` changed: the names from this node's children down, since a hero's gear has
    /// parts of the same names. A path that isn't there changes nothing: `GameArtTests` and each game's own art
    /// tests check that the ones relied on are drawn for every hero and child.
    func replacing(_ path: [String], _ change: (ArtNode) -> ArtNode) -> ArtNode {
        guard let next = path.first else { return change(self) }
        guard case .group(let children) = content else { return self }
        var node = self
        node.content = .group(children.map { child in
            child.part == next ? child.replacing(Array(path.dropFirst()), change) : child
        })
        return node
    }
}
